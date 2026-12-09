package cn.wfit.internship.score;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.auth.DataScopeGuard;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.score.dto.ScoreInputRequest;
import cn.wfit.internship.score.dto.ScoreResponse;
import cn.wfit.internship.score.dto.ScoreReviewRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;

@Service
public class ScoreService {

    private static final BigDecimal PROCESS_WEIGHT = new BigDecimal("0.3");
    private static final BigDecimal MATERIAL_WEIGHT = new BigDecimal("0.4");
    private static final BigDecimal DEFENSE_WEIGHT = new BigDecimal("0.3");

    private final JdbcTemplate jdbcTemplate;
    private final DataScopeGuard dataScopeGuard;

    public ScoreService(JdbcTemplate jdbcTemplate, DataScopeGuard dataScopeGuard) {
        this.jdbcTemplate = jdbcTemplate;
        this.dataScopeGuard = dataScopeGuard;
    }

    public PageResponse<ScoreResponse> list(int page, int pageSize, Long batchId, CurrentUser currentUser) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 200);
        String scopeSql;
        Object[] scopeArgs;
        switch (currentUser.primaryRole()) {
            case "TEACHER" -> {
                scopeSql = """
                        AND EXISTS (
                            SELECT 1 FROM intern_teacher_student ts
                            WHERE ts.student_id = s.student_id AND ts.teacher_id = ?
                              AND ts.is_deleted = 0
                        )
                        """;
                scopeArgs = new Object[]{currentUser.id()};
            }
            case "COLLEGE_ADMIN" -> {
                scopeSql = " AND u.dept_id = ?";
                scopeArgs = new Object[]{currentUser.managedDeptId()};
            }
            case "SCHOOL_ADMIN" -> {
                scopeSql = "";
                scopeArgs = new Object[]{};
            }
            default -> throw new AppException(ApiResponse.FORBIDDEN,
                    "current role cannot view scores");
        }

        String batchSql = batchId == null ? "" : " AND s.batch_id = ?";
        Object[] countArgs = new Object[scopeArgs.length + (batchId == null ? 0 : 1)];
        System.arraycopy(scopeArgs, 0, countArgs, 0, scopeArgs.length);
        if (batchId != null) {
            countArgs[scopeArgs.length] = batchId;
        }

        Long total = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM intern_score_detail s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                WHERE s.is_deleted = 0
                """ + scopeSql + batchSql,
                Long.class,
                countArgs
        );

        Object[] listArgs = new Object[countArgs.length + 2];
        System.arraycopy(countArgs, 0, listArgs, 0, countArgs.length);
        listArgs[countArgs.length] = safeSize;
        listArgs[countArgs.length + 1] = (safePage - 1) * safeSize;

        List<ScoreResponse> items = jdbcTemplate.query(
                """
                SELECT s.id, s.student_id, u.real_name AS student_name, u.student_no,
                       s.batch_id, b.batch_name, s.process_score, s.material_score, s.defense_score,
                       s.total_score, s.score_level, s.input_teacher_id, s.college_status,
                       s.school_status, s.publish_status, s.college_comment, s.school_comment
                FROM intern_score_detail s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                LEFT JOIN intern_batch b ON b.id = s.batch_id AND b.is_deleted = 0
                WHERE s.is_deleted = 0
                """ + scopeSql + batchSql + " " + """
                ORDER BY s.update_time DESC, s.id DESC
                LIMIT ? OFFSET ?
                """,
                (rs, rowNum) -> new ScoreResponse(
                        rs.getLong("id"),
                        rs.getLong("student_id"),
                        rs.getString("student_name"),
                        rs.getString("student_no"),
                        rs.getLong("batch_id"),
                        rs.getString("batch_name"),
                        rs.getBigDecimal("process_score"),
                        rs.getBigDecimal("material_score"),
                        rs.getBigDecimal("defense_score"),
                        rs.getBigDecimal("total_score"),
                        rs.getString("score_level"),
                        (Long) rs.getObject("input_teacher_id"),
                        rs.getString("college_status"),
                        rs.getString("school_status"),
                        rs.getString("publish_status"),
                        rs.getString("college_comment"),
                        rs.getString("school_comment")
                ),
                listArgs
        );
        return PageResponse.of(items, total == null ? 0 : total, safePage, safeSize);
    }

    @Transactional
    public ScoreResponse input(ScoreInputRequest request, CurrentUser currentUser) {
        assertRole(currentUser, "TEACHER", "score:input");
        dataScopeGuard.assertStudentAccess(currentUser, request.studentId());
        if (request.batchId() == null) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "batchId is required");
        }

        BigDecimal total = request.processScore().multiply(PROCESS_WEIGHT)
                .add(request.materialScore().multiply(MATERIAL_WEIGHT))
                .add(request.defenseScore().multiply(DEFENSE_WEIGHT))
                .setScale(2, RoundingMode.HALF_UP);
        String level = level(total);

        List<Long> existingIds = jdbcTemplate.queryForList(
                """
                SELECT id FROM intern_score_detail
                WHERE student_id = ? AND batch_id = ? AND is_deleted = 0
                """,
                Long.class,
                request.studentId(),
                request.batchId()
        );

        Long scoreId;
        if (existingIds.isEmpty()) {
            jdbcTemplate.update(
                    """
                    INSERT INTO intern_score_detail
                        (student_id, batch_id, process_score, material_score, defense_score,
                         total_score, score_level, input_teacher_id, college_status, school_status,
                         publish_status, create_time, update_time, is_deleted, version)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', 'PENDING', 'DRAFT',
                            CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                    """,
                    request.studentId(),
                    request.batchId(),
                    request.processScore(),
                    request.materialScore(),
                    request.defenseScore(),
                    total,
                    level,
                    currentUser.id()
            );
            scoreId = jdbcTemplate.queryForObject(
                    """
                    SELECT id FROM intern_score_detail
                    WHERE student_id = ? AND batch_id = ? AND is_deleted = 0
                    """,
                    Long.class,
                    request.studentId(),
                    request.batchId()
            );
        } else {
            scoreId = existingIds.get(0);
            jdbcTemplate.update(
                    """
                    UPDATE intern_score_detail
                    SET process_score = ?, material_score = ?, defense_score = ?,
                        total_score = ?, score_level = ?, input_teacher_id = ?,
                        college_status = 'PENDING', school_status = 'PENDING',
                        publish_status = 'DRAFT', update_time = CURRENT_TIMESTAMP
                    WHERE id = ? AND is_deleted = 0
                    """,
                    request.processScore(),
                    request.materialScore(),
                    request.defenseScore(),
                    total,
                    level,
                    currentUser.id(),
                    scoreId
            );
        }

        recordChange(scoreId, currentUser, "SCORE_INPUT", "成绩录入");
        return find(scoreId, currentUser);
    }

    @Transactional
    public ScoreResponse review(Long scoreId, ScoreReviewRequest request, CurrentUser currentUser, String stage) {
        ScoreResponse score = find(scoreId, currentUser);
        String decision = request.decision().trim().toUpperCase(Locale.ROOT);
        if (!List.of("APPROVED", "RETURNED").contains(decision)) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "decision must be APPROVED or RETURNED");
        }

        String column;
        String commentColumn;
        if ("college".equalsIgnoreCase(stage)) {
            assertRole(currentUser, "COLLEGE_ADMIN", "score:college-review");
            dataScopeGuard.assertStudentAccess(currentUser, score.studentId());
            column = "college_status";
            commentColumn = "college_comment";
        } else if ("school".equalsIgnoreCase(stage)) {
            assertRole(currentUser, "SCHOOL_ADMIN", "score:school-review");
            column = "school_status";
            commentColumn = "school_comment";
        } else {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "invalid review stage");
        }

        String updateSql = "UPDATE intern_score_detail SET " + column + " = ?, "
                + commentColumn + " = ?, update_time = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND is_deleted = 0";
        jdbcTemplate.update(
                updateSql,
                decision,
                request.comment() == null ? "" : request.comment().trim(),
                scoreId
        );

        recordChange(scoreId, currentUser,
                "college".equalsIgnoreCase(stage) ? "SCORE_COLLEGE_REVIEW" : "SCORE_SCHOOL_REVIEW",
                "成绩复核：" + decision);
        return find(scoreId, currentUser);
    }

    @Transactional
    public ScoreResponse publish(Long scoreId, CurrentUser currentUser) {
        assertRole(currentUser, "SCHOOL_ADMIN", "score:publish");
        ScoreResponse score = find(scoreId, currentUser);
        if (!"APPROVED".equalsIgnoreCase(score.collegeStatus())
                || !"APPROVED".equalsIgnoreCase(score.schoolStatus())) {
            throw new AppException(ApiResponse.CONFLICT, "score must be approved before publish");
        }
        if ("PUBLISHED".equalsIgnoreCase(score.publishStatus())) {
            throw new AppException(ApiResponse.CONFLICT, "score is already published");
        }

        jdbcTemplate.update(
                """
                UPDATE intern_score_detail
                SET publish_status = 'PUBLISHED', update_time = CURRENT_TIMESTAMP
                WHERE id = ? AND is_deleted = 0
                """,
                scoreId
        );
        recordChange(scoreId, currentUser, "SCORE_PUBLISH", "成绩发布");
        return find(scoreId, currentUser);
    }

    public ScoreResponse find(Long scoreId, CurrentUser currentUser) {
        List<ScoreResponse> rows = jdbcTemplate.query(
                """
                SELECT s.id, s.student_id, u.real_name AS student_name, u.student_no,
                       s.batch_id, b.batch_name, s.process_score, s.material_score, s.defense_score,
                       s.total_score, s.score_level, s.input_teacher_id, s.college_status,
                       s.school_status, s.publish_status, s.college_comment, s.school_comment
                FROM intern_score_detail s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                LEFT JOIN intern_batch b ON b.id = s.batch_id AND b.is_deleted = 0
                WHERE s.id = ? AND s.is_deleted = 0
                """,
                (rs, rowNum) -> new ScoreResponse(
                        rs.getLong("id"),
                        rs.getLong("student_id"),
                        rs.getString("student_name"),
                        rs.getString("student_no"),
                        rs.getLong("batch_id"),
                        rs.getString("batch_name"),
                        rs.getBigDecimal("process_score"),
                        rs.getBigDecimal("material_score"),
                        rs.getBigDecimal("defense_score"),
                        rs.getBigDecimal("total_score"),
                        rs.getString("score_level"),
                        (Long) rs.getObject("input_teacher_id"),
                        rs.getString("college_status"),
                        rs.getString("school_status"),
                        rs.getString("publish_status"),
                        rs.getString("college_comment"),
                        rs.getString("school_comment")
                ),
                scoreId
        );
        if (rows.isEmpty()) {
            throw new AppException(ApiResponse.NOT_FOUND, "score not found");
        }
        return rows.get(0);
    }

    private void assertRole(CurrentUser currentUser, String role, String permission) {
        if (!role.equals(currentUser.primaryRole()) || !currentUser.hasPermission(permission)) {
            throw new AppException(ApiResponse.FORBIDDEN, "current role cannot manage scores");
        }
    }

    private void recordChange(Long scoreId, CurrentUser currentUser, String action, String reason) {
        jdbcTemplate.update(
                """
                INSERT INTO score_change_log
                    (score_id, changed_by, before_data, after_data, change_reason, changed_at,
                     create_time, update_time, is_deleted, version)
                VALUES (?, ?, '{}', '{}', ?, CURRENT_TIMESTAMP,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                scoreId,
                currentUser.id(),
                reason
        );
    }

    private String level(BigDecimal total) {
        if (total.compareTo(new BigDecimal("90")) >= 0) {
            return "优秀";
        }
        if (total.compareTo(new BigDecimal("80")) >= 0) {
            return "良好";
        }
        if (total.compareTo(new BigDecimal("60")) >= 0) {
            return "及格";
        }
        return "不及格";
    }
}