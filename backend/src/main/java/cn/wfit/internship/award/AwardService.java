package cn.wfit.internship.award;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.auth.DataScopeGuard;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.award.dto.AwardApplicationRequest;
import cn.wfit.internship.award.dto.AwardApplicationResponse;
import cn.wfit.internship.award.dto.AwardObjectionRequest;
import cn.wfit.internship.award.dto.AwardPublicityRequest;
import cn.wfit.internship.award.dto.AwardPublicityResponse;
import cn.wfit.internship.award.dto.AwardReviewRequest;
import cn.wfit.internship.award.dto.AwardRuleRequest;
import cn.wfit.internship.award.dto.AwardRuleResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class AwardService {

    private final JdbcTemplate jdbcTemplate;
    private final DataScopeGuard dataScopeGuard;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AwardService(JdbcTemplate jdbcTemplate, DataScopeGuard dataScopeGuard) {
        this.jdbcTemplate = jdbcTemplate;
        this.dataScopeGuard = dataScopeGuard;
    }

    public List<AwardRuleResponse> listRules() {
        return jdbcTemplate.query(
                """
                SELECT r.id, r.batch_id, b.batch_code, r.award_type, r.condition_json,
                       r.quota_json, r.publicity_days, r.status
                FROM award_rule r
                LEFT JOIN intern_batch b ON b.id = r.batch_id AND b.is_deleted = 0
                WHERE r.is_deleted = 0
                ORDER BY r.batch_id, r.award_type
                """,
                (rs, rowNum) -> ruleFromResultSet(rs)
        );
    }

    @Transactional
    public AwardRuleResponse createRule(AwardRuleRequest request, CurrentUser currentUser) {
        assertRole(currentUser, "SCHOOL_ADMIN", "award:manage");
        validateJson(request.conditionJson(), "conditionJson");
        validateJson(request.quotaJson(), "quotaJson");
        String awardType = request.awardType().trim().toUpperCase(Locale.ROOT);
        jdbcTemplate.update(
                """
                INSERT INTO award_rule
                    (batch_id, award_type, condition_json, quota_json, publicity_days, status,
                     create_time, update_time, created_by, updated_by, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, ?, ?, 0, 0)
                """,
                request.batchId(),
                awardType,
                request.conditionJson(),
                request.quotaJson(),
                request.publicityDays() == null ? 5 : request.publicityDays(),
                request.status() == null ? "ACTIVE" : request.status(),
                currentUser.id(),
                currentUser.id()
        );
        Long id = jdbcTemplate.queryForObject(
                """
                SELECT id FROM award_rule
                WHERE batch_id = ? AND award_type = ? AND is_deleted = 0
                """,
                Long.class,
                request.batchId(),
                awardType
        );
        return findRule(id);
    }

    @Transactional
    public AwardRuleResponse updateRule(Long id, AwardRuleRequest request, CurrentUser currentUser) {
        assertRole(currentUser, "SCHOOL_ADMIN", "award:manage");
        validateJson(request.conditionJson(), "conditionJson");
        validateJson(request.quotaJson(), "quotaJson");
        int updated = jdbcTemplate.update(
                """
                UPDATE award_rule
                SET condition_json = ?, quota_json = ?, publicity_days = ?, status = ?,
                    update_time = CURRENT_TIMESTAMP, updated_by = ?
                WHERE id = ? AND is_deleted = 0
                """,
                request.conditionJson(),
                request.quotaJson(),
                request.publicityDays() == null ? 5 : request.publicityDays(),
                request.status() == null ? "ACTIVE" : request.status(),
                currentUser.id(),
                id
        );
        if (updated != 1) {
            throw new AppException(ApiResponse.NOT_FOUND, "award rule not found");
        }
        return findRule(id);
    }

    public PageResponse<AwardApplicationResponse> listApplications(
            int page, int pageSize, String awardType, CurrentUser currentUser) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 200);
        boolean hasType = awardType != null && !awardType.isBlank();
        String typeSql = hasType ? " AND a.award_type = ?" : "";
        Object[] typeArgs = hasType
                ? new Object[]{awardType.trim().toUpperCase(Locale.ROOT)}
                : new Object[]{};

        String scopeSql;
        Object[] scopeArgs;
        switch (currentUser.primaryRole()) {
            case "STUDENT" -> {
                scopeSql = " AND a.applicant_id = ?";
                scopeArgs = new Object[]{currentUser.id()};
            }
            case "TEACHER" -> {
                scopeSql = """
                        AND (
                            a.applicant_id = ?
                            OR EXISTS (
                                SELECT 1 FROM intern_teacher_student ts
                                WHERE ts.teacher_id = ? AND ts.student_id = a.applicant_id AND ts.is_deleted = 0
                            )
                        )
                        """;
                scopeArgs = new Object[]{currentUser.id(), currentUser.id()};
            }
            case "COLLEGE_ADMIN" -> {
                scopeSql = """
                        AND EXISTS (
                            SELECT 1 FROM sys_user u
                            WHERE u.id = a.applicant_id AND u.dept_id = ? AND u.is_deleted = 0
                        )
                        """;
                scopeArgs = new Object[]{currentUser.managedDeptId()};
            }
            case "SCHOOL_ADMIN" -> {
                scopeSql = "";
                scopeArgs = new Object[]{};
            }
            default -> throw new AppException(ApiResponse.FORBIDDEN,
                    "current role cannot view award applications");
        }

        Object[] countArgs = concat(typeArgs, scopeArgs);
        Long total = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM award_application a
                WHERE a.is_deleted = 0
                """ + typeSql + scopeSql,
                Long.class,
                countArgs
        );

        Object[] listArgs = concat(countArgs, new Object[]{safeSize, (safePage - 1) * safeSize});
        List<AwardApplicationResponse> items = jdbcTemplate.query(
                """
                SELECT a.id, a.award_type, a.applicant_id, u.real_name AS applicant_name,
                       a.batch_id, b.batch_code, a.reason, a.support_file_json,
                       a.teacher_comment, a.college_rank, a.college_status, a.school_status,
                       a.publicity_status, a.final_status, a.objection, a.objection_result
                FROM award_application a
                JOIN sys_user u ON u.id = a.applicant_id AND u.is_deleted = 0
                LEFT JOIN intern_batch b ON b.id = a.batch_id AND b.is_deleted = 0
                WHERE a.is_deleted = 0
                """ + typeSql + scopeSql + " " + """
                ORDER BY a.create_time DESC, a.id DESC
                LIMIT ? OFFSET ?
                """,
                (rs, rowNum) -> applicationFromResultSet(rs),
                listArgs
        );
        return PageResponse.of(items, total == null ? 0 : total, safePage, safeSize);
    }

    @Transactional
    public AwardApplicationResponse createApplication(AwardApplicationRequest request, CurrentUser currentUser) {
        Long applicantId = request.applicantId();
        if ("STUDENT".equals(currentUser.primaryRole())) {
            if (!currentUser.id().equals(applicantId)) {
                throw new AppException(ApiResponse.FORBIDDEN, "students can only apply for themselves");
            }
        } else if ("TEACHER".equals(currentUser.primaryRole())) {
            dataScopeGuard.assertStudentAccess(currentUser, applicantId);
        } else if (!"SCHOOL_ADMIN".equals(currentUser.primaryRole())) {
            throw new AppException(ApiResponse.FORBIDDEN, "current role cannot submit award application");
        }

        String awardType = request.awardType().trim().toUpperCase(Locale.ROOT);
        validateRule(request.batchId(), awardType);
        jdbcTemplate.update(
                """
                INSERT INTO award_application
                    (award_type, applicant_id, batch_id, reason, support_file_json, teacher_comment,
                     college_status, school_status, publicity_status, final_status,
                     create_time, update_time, created_by, updated_by, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, ?, 'PENDING', 'PENDING', 'NOT_PUBLICIZED', 'PENDING',
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, ?, ?, 0, 0)
                """,
                awardType,
                applicantId,
                request.batchId(),
                request.reason(),
                request.supportFileJson(),
                request.teacherComment(),
                currentUser.id(),
                currentUser.id()
        );
        Long id = jdbcTemplate.queryForObject(
                """
                SELECT id FROM award_application
                WHERE award_type = ? AND applicant_id = ? AND batch_id = ? AND is_deleted = 0
                """,
                Long.class,
                awardType,
                applicantId,
                request.batchId()
        );
        return findApplication(id);
    }

    @Transactional
    public AwardApplicationResponse review(
            Long id, AwardReviewRequest request, CurrentUser currentUser, String stage) {
        AwardApplicationResponse application = findApplication(id);
        String decision = request.decision().trim().toUpperCase(Locale.ROOT);
        if (!List.of("APPROVED", "RETURNED", "REJECTED").contains(decision)) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "decision must be APPROVED, RETURNED or REJECTED");
        }

        String column;
        String finalColumn = null;
        if ("college".equalsIgnoreCase(stage)) {
            assertRole(currentUser, "COLLEGE_ADMIN", "award:college-review");
            dataScopeGuard.assertStudentAccess(currentUser, application.applicantId());
            column = "college_status";
        } else if ("school".equalsIgnoreCase(stage)) {
            assertRole(currentUser, "SCHOOL_ADMIN", "award:school-review");
            column = "school_status";
            finalColumn = "final_status";
        } else {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "invalid review stage");
        }

        String finalValue = "APPROVED".equalsIgnoreCase(decision)
                ? ("college".equalsIgnoreCase(stage) ? "APPROVED" : "SELECTED")
                : ("RETURNED".equalsIgnoreCase(decision) ? "RETURNED" : "REJECTED");

        StringBuilder sql = new StringBuilder("UPDATE award_application SET ").append(column).append(" = ?");
        if (finalColumn != null) {
            sql.append(", ").append(finalColumn).append(" = ?");
        }
        if ("college".equalsIgnoreCase(stage) && request.rank() != null) {
            sql.append(", college_rank = ?");
        }
        if (request.comment() != null && !request.comment().isBlank()) {
            sql.append(", teacher_comment = ?");
        }
        sql.append(", update_time = CURRENT_TIMESTAMP WHERE id = ? AND is_deleted = 0");

        List<Object> args = new java.util.ArrayList<>();
        args.add(decision);
        if (finalColumn != null) {
            args.add(finalValue);
        }
        if ("college".equalsIgnoreCase(stage) && request.rank() != null) {
            args.add(request.rank());
        }
        if (request.comment() != null && !request.comment().isBlank()) {
            args.add(request.comment().trim());
        }
        args.add(id);
        jdbcTemplate.update(sql.toString(), args.toArray());
        return findApplication(id);
    }

    @Transactional
    public AwardApplicationResponse addObjection(
            Long id, AwardObjectionRequest request, CurrentUser currentUser) {
        AwardApplicationResponse application = findApplication(id);
        if (!currentUser.id().equals(application.applicantId())
                && !"COLLEGE_ADMIN".equals(currentUser.primaryRole())
                && !"SCHOOL_ADMIN".equals(currentUser.primaryRole())) {
            throw new AppException(ApiResponse.FORBIDDEN, "current role cannot submit objection");
        }
        if (!"PUBLICIZED".equalsIgnoreCase(application.publicityStatus())) {
            throw new AppException(ApiResponse.CONFLICT, "application is not publicized");
        }
        StringBuilder sql = new StringBuilder("UPDATE award_application SET objection = ?");
        if (request.objectionResult() != null && !request.objectionResult().isBlank()) {
            sql.append(", objection_result = ?");
        }
        sql.append(", update_time = CURRENT_TIMESTAMP WHERE id = ? AND is_deleted = 0");
        Object[] args = request.objectionResult() == null || request.objectionResult().isBlank()
                ? new Object[]{request.objection().trim(), id}
                : new Object[]{request.objection().trim(), request.objectionResult().trim(), id};
        jdbcTemplate.update(sql.toString(), args);
        return findApplication(id);
    }

    public List<AwardPublicityResponse> listPublicity() {
        return jdbcTemplate.query(
                """
                SELECT p.id, p.batch_id, b.batch_code, p.publicity_type, p.title, p.content,
                       p.start_at, p.end_at, p.status, p.published_by
                FROM award_publicity p
                LEFT JOIN intern_batch b ON b.id = p.batch_id AND b.is_deleted = 0
                WHERE p.is_deleted = 0
                ORDER BY p.start_at DESC, p.id DESC
                """,
                (rs, rowNum) -> publicityFromResultSet(rs)
        );
    }

    @Transactional
    public AwardPublicityResponse createPublicity(AwardPublicityRequest request, CurrentUser currentUser) {
        assertRole(currentUser, "SCHOOL_ADMIN", "award:manage");
        if (!request.endAt().isAfter(request.startAt())) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "endAt must be after startAt");
        }
        jdbcTemplate.update(
                """
                INSERT INTO award_publicity
                    (batch_id, publicity_type, title, content, start_at, end_at, status,
                     create_time, update_time, created_by, updated_by, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, ?, 'SCHEDULED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, ?, ?, 0, 0)
                """,
                request.batchId(),
                request.publicityType().trim().toUpperCase(Locale.ROOT),
                request.title(),
                request.content(),
                request.startAt(),
                request.endAt(),
                currentUser.id(),
                currentUser.id()
        );
        Long id = jdbcTemplate.queryForObject(
                """
                SELECT id FROM award_publicity
                WHERE batch_id = ? AND publicity_type = ? AND title = ? AND is_deleted = 0
                ORDER BY id DESC LIMIT 1
                """,
                Long.class,
                request.batchId(),
                request.publicityType().trim().toUpperCase(Locale.ROOT),
                request.title()
        );
        return findPublicity(id);
    }

    @Transactional
    public AwardPublicityResponse publishPublicity(Long id, CurrentUser currentUser) {
        assertRole(currentUser, "SCHOOL_ADMIN", "award:publicity");
        int updated = jdbcTemplate.update(
                """
                UPDATE award_publicity
                SET status = 'PUBLISHED', published_by = ?, update_time = CURRENT_TIMESTAMP
                WHERE id = ? AND is_deleted = 0
                """,
                currentUser.id(),
                id
        );
        if (updated != 1) {
            throw new AppException(ApiResponse.NOT_FOUND, "publicity not found");
        }
        jdbcTemplate.update(
                """
                UPDATE award_application
                SET publicity_status = 'PUBLICIZED', update_time = CURRENT_TIMESTAMP
                WHERE batch_id = (SELECT batch_id FROM award_publicity WHERE id = ?)
                  AND is_deleted = 0
                """,
                id
        );
        return findPublicity(id);
    }

    private AwardRuleResponse findRule(Long id) {
        List<AwardRuleResponse> rows = jdbcTemplate.query(
                """
                SELECT r.id, r.batch_id, b.batch_code, r.award_type, r.condition_json,
                       r.quota_json, r.publicity_days, r.status
                FROM award_rule r
                LEFT JOIN intern_batch b ON b.id = r.batch_id AND b.is_deleted = 0
                WHERE r.id = ? AND r.is_deleted = 0
                """,
                (rs, rowNum) -> ruleFromResultSet(rs),
                id
        );
        if (rows.isEmpty()) {
            throw new AppException(ApiResponse.NOT_FOUND, "award rule not found");
        }
        return rows.get(0);
    }

    private AwardApplicationResponse findApplication(Long id) {
        List<AwardApplicationResponse> rows = jdbcTemplate.query(
                """
                SELECT a.id, a.award_type, a.applicant_id, u.real_name AS applicant_name,
                       a.batch_id, b.batch_code, a.reason, a.support_file_json,
                       a.teacher_comment, a.college_rank, a.college_status, a.school_status,
                       a.publicity_status, a.final_status, a.objection, a.objection_result
                FROM award_application a
                JOIN sys_user u ON u.id = a.applicant_id AND u.is_deleted = 0
                LEFT JOIN intern_batch b ON b.id = a.batch_id AND b.is_deleted = 0
                WHERE a.id = ? AND a.is_deleted = 0
                """,
                (rs, rowNum) -> applicationFromResultSet(rs),
                id
        );
        if (rows.isEmpty()) {
            throw new AppException(ApiResponse.NOT_FOUND, "award application not found");
        }
        return rows.get(0);
    }

    private AwardPublicityResponse findPublicity(Long id) {
        List<AwardPublicityResponse> rows = jdbcTemplate.query(
                """
                SELECT p.id, p.batch_id, b.batch_code, p.publicity_type, p.title, p.content,
                       p.start_at, p.end_at, p.status, p.published_by
                FROM award_publicity p
                LEFT JOIN intern_batch b ON b.id = p.batch_id AND b.is_deleted = 0
                WHERE p.id = ? AND p.is_deleted = 0
                """,
                (rs, rowNum) -> publicityFromResultSet(rs),
                id
        );
        if (rows.isEmpty()) {
            throw new AppException(ApiResponse.NOT_FOUND, "publicity not found");
        }
        return rows.get(0);
    }

    private void validateRule(Long batchId, String awardType) {
        List<Long> ids = jdbcTemplate.queryForList(
                """
                SELECT id FROM award_rule
                WHERE batch_id = ? AND award_type = ? AND status = 'ACTIVE' AND is_deleted = 0
                """,
                Long.class,
                batchId,
                awardType
        );
        if (ids.isEmpty()) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "active award rule not found");
        }
    }

    private void validateJson(String json, String field) {
        try {
            objectMapper.readTree(json);
        } catch (Exception exception) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    field + " must be valid JSON", exception);
        }
    }

    private void assertRole(CurrentUser currentUser, String role, String permission) {
        if (!role.equals(currentUser.primaryRole()) || !currentUser.hasPermission(permission)) {
            throw new AppException(ApiResponse.FORBIDDEN, "current role cannot manage awards");
        }
    }

    private AwardRuleResponse ruleFromResultSet(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new AwardRuleResponse(
                rs.getLong("id"),
                rs.getLong("batch_id"),
                rs.getString("batch_code"),
                rs.getString("award_type"),
                rs.getString("condition_json"),
                rs.getString("quota_json"),
                rs.getInt("publicity_days"),
                rs.getString("status")
        );
    }

    private AwardApplicationResponse applicationFromResultSet(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new AwardApplicationResponse(
                rs.getLong("id"),
                rs.getString("award_type"),
                rs.getLong("applicant_id"),
                rs.getString("applicant_name"),
                rs.getLong("batch_id"),
                rs.getString("batch_code"),
                rs.getString("reason"),
                rs.getString("support_file_json"),
                rs.getString("teacher_comment"),
                (Integer) rs.getObject("college_rank"),
                rs.getString("college_status"),
                rs.getString("school_status"),
                rs.getString("publicity_status"),
                rs.getString("final_status"),
                rs.getString("objection"),
                rs.getString("objection_result")
        );
    }

    private AwardPublicityResponse publicityFromResultSet(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new AwardPublicityResponse(
                rs.getLong("id"),
                rs.getLong("batch_id"),
                rs.getString("batch_code"),
                rs.getString("publicity_type"),
                rs.getString("title"),
                rs.getString("content"),
                rs.getTimestamp("start_at") == null
                        ? null
                        : rs.getTimestamp("start_at").toLocalDateTime(),
                rs.getTimestamp("end_at") == null
                        ? null
                        : rs.getTimestamp("end_at").toLocalDateTime(),
                rs.getString("status"),
                (Long) rs.getObject("published_by")
        );
    }

    private Object[] concat(Object[] first, Object[] second) {
        Object[] result = new Object[first.length + second.length];
        System.arraycopy(first, 0, result, 0, first.length);
        System.arraycopy(second, 0, result, first.length, second.length);
        return result;
    }
}