package cn.wfit.internship.dispersed;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.auth.DataScopeGuard;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.dispersed.dto.DispersedApplicationRequest;
import cn.wfit.internship.dispersed.dto.DispersedApplicationResponse;
import cn.wfit.internship.dispersed.dto.DispersedLetterRequest;
import cn.wfit.internship.dispersed.dto.DispersedLetterResponse;
import cn.wfit.internship.dispersed.dto.DispersedReviewRequest;
import cn.wfit.internship.message.NoticeService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
public class DispersedService {

    private final JdbcTemplate jdbcTemplate;
    private final DataScopeGuard dataScopeGuard;
    private final NoticeService noticeService;

    public DispersedService(
            JdbcTemplate jdbcTemplate,
            DataScopeGuard dataScopeGuard,
            NoticeService noticeService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.dataScopeGuard = dataScopeGuard;
        this.noticeService = noticeService;
    }

    public PageResponse<DispersedApplicationResponse> list(
            int page, int pageSize, CurrentUser currentUser
    ) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 200);
        String scope;
        Object[] args;
        switch (currentUser.primaryRole()) {
            case "STUDENT" -> {
                scope = " AND a.student_id = ?";
                args = new Object[]{currentUser.id()};
            }
            case "TEACHER" -> {
                scope = """
                        AND EXISTS (
                            SELECT 1 FROM intern_teacher_student ts
                            WHERE ts.teacher_id = ? AND ts.student_id = a.student_id
                              AND ts.batch_id = a.batch_id AND ts.is_deleted = 0
                        )
                        """;
                args = new Object[]{currentUser.id()};
            }
            case "COLLEGE_ADMIN" -> {
                scope = " AND u.dept_id = ?";
                args = new Object[]{currentUser.managedDeptId()};
            }
            case "SCHOOL_ADMIN" -> {
                scope = "";
                args = new Object[]{};
            }
            default -> {
                scope = " AND 1 = 0";
                args = new Object[]{};
            }
        }

        Long total = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM dispersed_application a
                JOIN sys_user u ON u.id = a.student_id AND u.is_deleted = 0
                WHERE a.is_deleted = 0
                """ + scope,
                Long.class,
                args
        );
        List<DispersedApplicationResponse> items = jdbcTemplate.query(
                selectSql() + scope + """
                        ORDER BY a.create_time DESC, a.id DESC
                        LIMIT ? OFFSET ?
                        """,
                (rs, rowNum) -> mapApplication(rs),
                concat(args, new Object[]{safeSize, (safePage - 1) * safeSize})
        );
        return PageResponse.of(items, total == null ? 0 : total, safePage, safeSize);
    }

    public DispersedApplicationResponse find(Long id, CurrentUser currentUser) {
        DispersedApplicationResponse record = findInternal(id);
        dataScopeGuard.assertStudentAccess(currentUser, record.studentId());
        return record;
    }

    @Transactional
    public DispersedApplicationResponse create(
            DispersedApplicationRequest request, CurrentUser currentUser
    ) {
        if (currentUser == null || !"STUDENT".equals(currentUser.primaryRole())) {
            throw new AppException(ApiResponse.FORBIDDEN, "only students can apply");
        }
        Integer batchCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM intern_batch WHERE id = ? AND is_deleted = 0",
                Integer.class,
                request.batchId()
        );
        if (batchCount == null || batchCount == 0) {
            throw new AppException(ApiResponse.NOT_FOUND, "batch not found");
        }
        Integer existing = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM dispersed_application
                WHERE student_id = ? AND batch_id = ? AND is_deleted = 0
                """,
                Integer.class,
                currentUser.id(),
                request.batchId()
        );
        if (existing != null && existing > 0) {
            throw new AppException(ApiResponse.CONFLICT, "application already exists");
        }
        Integer fileOwner = jdbcTemplate.queryForObject(
                "SELECT uploader_id FROM material_file WHERE id = ? AND is_deleted = 0",
                Integer.class,
                request.parentConsentFileId()
        );
        if (fileOwner == null) {
            throw new AppException(ApiResponse.NOT_FOUND, "parent consent file not found");
        }
        if (!currentUser.id().equals(fileOwner.longValue())) {
            throw new AppException(ApiResponse.FORBIDDEN, "parent consent file must be uploaded by current student");
        }

        jdbcTemplate.update(
                """
                INSERT INTO dispersed_application
                    (student_id, batch_id, unit_name, unit_credit_code, unit_address, position,
                     enterprise_mentor, mentor_phone, parent_consent_file_id,
                     teacher_status, college_status, final_status,
                     create_time, update_time, created_by, updated_by, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', 'PENDING', 'PENDING',
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, ?, ?, 0, 0)
                """,
                currentUser.id(),
                request.batchId(),
                request.unitName().trim(),
                request.unitCreditCode().trim(),
                request.unitAddress().trim(),
                request.position().trim(),
                request.enterpriseMentor().trim(),
                request.mentorPhone().trim(),
                request.parentConsentFileId(),
                currentUser.id(),
                currentUser.id()
        );
        Long id = jdbcTemplate.queryForObject(
                """
                SELECT id FROM dispersed_application
                WHERE student_id = ? AND batch_id = ? AND is_deleted = 0
                """,
                Long.class,
                currentUser.id(),
                request.batchId()
        );
        jdbcTemplate.update(
                """
                UPDATE intern_student_info
                SET intern_type = 'DISPERSED', unit_name = ?, unit_credit_code = ?,
                    unit_address = ?, position = ?, enterprise_mentor = ?, mentor_phone = ?,
                    update_time = CURRENT_TIMESTAMP, updated_by = ?
                WHERE student_id = ? AND batch_id = ? AND is_deleted = 0
                """,
                request.unitName(),
                request.unitCreditCode(),
                request.unitAddress(),
                request.position(),
                request.enterpriseMentor(),
                request.mentorPhone(),
                currentUser.id(),
                currentUser.id(),
                request.batchId()
        );
        notifyReviewers(id, currentUser, "分散实习申请待审核");
        return find(id, currentUser);
    }

    @Transactional
    public DispersedApplicationResponse review(
            Long id, DispersedReviewRequest request, CurrentUser currentUser, String stage
    ) {
        DispersedApplicationResponse application = findInternal(id);
        String decision = request.decision().toUpperCase(Locale.ROOT);
        if (!List.of("APPROVED", "REJECTED").contains(decision)) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "invalid decision");
        }
        if ("teacher".equals(stage)) {
            assertAssignedTeacher(application.studentId(), application.batchId(), currentUser);
            if (!"PENDING".equals(application.teacherStatus())) {
                throw new AppException(ApiResponse.CONFLICT, "teacher review already completed");
            }
            jdbcTemplate.update(
                    """
                    UPDATE dispersed_application
                    SET teacher_status = ?, teacher_comment = ?, final_status = ?,
                        update_time = CURRENT_TIMESTAMP, updated_by = ?
                    WHERE id = ? AND is_deleted = 0 AND teacher_status = 'PENDING'
                    """,
                    decision,
                    normalizeComment(request.comment()),
                    "REJECTED".equals(decision) ? "REJECTED" : "PENDING",
                    currentUser.id(),
                    id
            );
        } else if ("college".equals(stage)) {
            if (!"COLLEGE_ADMIN".equals(currentUser.primaryRole())
                    && !"SCHOOL_ADMIN".equals(currentUser.primaryRole())) {
                throw new AppException(ApiResponse.FORBIDDEN, "current role cannot review");
            }
            if (!"APPROVED".equals(application.teacherStatus())) {
                throw new AppException(ApiResponse.CONFLICT, "teacher review must be approved first");
            }
            if (!"PENDING".equals(application.collegeStatus())) {
                throw new AppException(ApiResponse.CONFLICT, "college review already completed");
            }
            if ("COLLEGE_ADMIN".equals(currentUser.primaryRole())) {
                Long studentDeptId = jdbcTemplate.queryForObject(
                        "SELECT dept_id FROM sys_user WHERE id = ? AND is_deleted = 0",
                        Long.class,
                        application.studentId()
                );
                if (studentDeptId == null || !studentDeptId.equals(currentUser.managedDeptId())) {
                    throw new AppException(ApiResponse.FORBIDDEN, "access denied for current data scope");
                }
            }
            jdbcTemplate.update(
                    """
                    UPDATE dispersed_application
                    SET college_status = ?, college_comment = ?, final_status = ?,
                        update_time = CURRENT_TIMESTAMP, updated_by = ?
                    WHERE id = ? AND is_deleted = 0 AND college_status = 'PENDING'
                    """,
                    decision,
                    normalizeComment(request.comment()),
                    decision,
                    currentUser.id(),
                    id
            );
        } else {
            throw new AppException(ApiResponse.BAD_REQUEST, "invalid review stage");
        }

        noticeService.create(
                application.studentId(),
                "DISPERSED_APPLICATION_REVIEW",
                "分散实习申请审核结果",
                "teacher".equals(stage)
                        ? "指导教师已完成初审，请关注后续学院复核。"
                        : "学院已完成复核，请查看最终结果。",
                "DISPERSED_APPLICATION",
                id,
                "/dispersed",
                currentUser.id()
        );
        return find(id, currentUser);
    }

    @Transactional
    public DispersedLetterResponse requestLetter(
            Long applicationId, DispersedLetterRequest request, CurrentUser currentUser
    ) {
        DispersedApplicationResponse application = findInternal(applicationId);
        dataScopeGuard.assertStudentAccess(currentUser, application.studentId());
        if (!"APPROVED".equals(application.finalStatus())) {
            throw new AppException(ApiResponse.CONFLICT, "application must be approved before requesting letter");
        }
        if (application.letterId() != null) {
            throw new AppException(ApiResponse.CONFLICT, "letter already requested");
        }
        String mode = request.generateMode().toUpperCase(Locale.ROOT);
        if (!List.of("ELECTRONIC", "PAPER").contains(mode)) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "invalid generate mode");
        }
        String batchCode = application.batchCode() == null ? "BATCH" : application.batchCode();
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM dispersed_letter WHERE is_deleted = 0",
                Integer.class
        );
        String letterNo = "WFIT-" + sanitize(batchCode) + "-"
                + String.format("%04d", (count == null ? 0 : count) + 1);
        jdbcTemplate.update(
                """
                INSERT INTO dispersed_letter
                    (application_id, letter_no, generate_mode, receive_status,
                     create_time, update_time, created_by, updated_by, is_deleted, version)
                VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, ?, ?, 0, 0)
                """,
                applicationId,
                letterNo,
                mode,
                "ELECTRONIC".equals(mode) ? "NOT_RECEIVED" : "PENDING_RECEIPT",
                currentUser.id(),
                currentUser.id()
        );
        Long letterId = jdbcTemplate.queryForObject(
                "SELECT id FROM dispersed_letter WHERE application_id = ? AND is_deleted = 0",
                Long.class,
                applicationId
        );
        return findLetter(letterId);
    }

    public DispersedLetterResponse markReceived(Long letterId, CurrentUser currentUser) {
        if (!List.of("COLLEGE_ADMIN", "SCHOOL_ADMIN").contains(currentUser.primaryRole())) {
            throw new AppException(ApiResponse.FORBIDDEN, "current role cannot confirm receipt");
        }
        DispersedLetterResponse letter = findLetter(letterId);
        if ("RECEIVED".equals(letter.receiveStatus())) {
            throw new AppException(ApiResponse.CONFLICT, "letter already received");
        }
        jdbcTemplate.update(
                """
                UPDATE dispersed_letter
                SET receive_status = 'RECEIVED', received_by = ?, received_at = CURRENT_TIMESTAMP,
                    update_time = CURRENT_TIMESTAMP, updated_by = ?
                WHERE id = ? AND is_deleted = 0
                """,
                currentUser.id(),
                currentUser.id(),
                letterId
        );
        return findLetter(letterId);
    }

    public DispersedLetterResponse findLetter(Long letterId) {
        List<DispersedLetterResponse> rows = jdbcTemplate.query(
                """
                SELECT id, application_id, letter_no, generate_mode, file_id,
                       receive_status, received_at
                FROM dispersed_letter
                WHERE id = ? AND is_deleted = 0
                """,
                (rs, rowNum) -> new DispersedLetterResponse(
                        rs.getLong("id"),
                        rs.getLong("application_id"),
                        rs.getString("letter_no"),
                        rs.getString("generate_mode"),
                        (Long) rs.getObject("file_id"),
                        rs.getString("receive_status"),
                        rs.getTimestamp("received_at") == null
                                ? null
                                : rs.getTimestamp("received_at").toLocalDateTime()
                ),
                letterId
        );
        if (rows.isEmpty()) {
            throw new AppException(ApiResponse.NOT_FOUND, "letter not found");
        }
        return rows.get(0);
    }

    private DispersedApplicationResponse findInternal(Long id) {
        List<DispersedApplicationResponse> rows = jdbcTemplate.query(
                selectSql() + " AND a.id = ?",
                (rs, rowNum) -> mapApplication(rs),
                id
        );
        if (rows.isEmpty()) {
            throw new AppException(ApiResponse.NOT_FOUND, "application not found");
        }
        return rows.get(0);
    }

    private void assertAssignedTeacher(Long studentId, Long batchId, CurrentUser currentUser) {
        if (!"TEACHER".equals(currentUser.primaryRole())) {
            throw new AppException(ApiResponse.FORBIDDEN, "current role cannot review");
        }
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM intern_teacher_student
                WHERE teacher_id = ? AND student_id = ? AND batch_id = ? AND is_deleted = 0
                """,
                Integer.class,
                currentUser.id(),
                studentId,
                batchId
        );
        if (count == null || count == 0) {
            throw new AppException(ApiResponse.FORBIDDEN, "access denied for current data scope");
        }
    }

    private void notifyReviewers(Long applicationId, CurrentUser currentUser, String title) {
        DispersedApplicationResponse application = findInternal(applicationId);
        List<Long> teacherIds = jdbcTemplate.queryForList(
                """
                SELECT teacher_id FROM intern_teacher_student
                WHERE student_id = ? AND batch_id = ? AND is_deleted = 0
                """,
                Long.class,
                application.studentId(),
                application.batchId()
        );
        for (Long teacherId : teacherIds) {
            noticeService.create(teacherId, "DISPERSED_APPLICATION", title,
                    "请审核分散实习申请。", "DISPERSED_APPLICATION", applicationId,
                    "/dispersed", currentUser.id());
        }
    }

    private String selectSql() {
        return """
                SELECT a.id, a.student_id, u.real_name AS student_name, u.student_no,
                       a.batch_id, b.batch_code, a.unit_name, a.unit_credit_code, a.unit_address,
                       a.position, a.enterprise_mentor, a.mentor_phone, a.parent_consent_file_id,
                       a.teacher_status, a.college_status, a.final_status,
                       a.teacher_comment, a.college_comment,
                       l.id AS letter_id, l.letter_no, l.generate_mode, l.receive_status,
                       a.create_time
                FROM dispersed_application a
                JOIN sys_user u ON u.id = a.student_id AND u.is_deleted = 0
                LEFT JOIN intern_batch b ON b.id = a.batch_id AND b.is_deleted = 0
                LEFT JOIN dispersed_letter l ON l.application_id = a.id AND l.is_deleted = 0
                WHERE a.is_deleted = 0
                """;
    }

    private DispersedApplicationResponse mapApplication(java.sql.ResultSet rs)
            throws java.sql.SQLException {
        return new DispersedApplicationResponse(
                rs.getLong("id"),
                rs.getLong("student_id"),
                rs.getString("student_name"),
                rs.getString("student_no"),
                rs.getLong("batch_id"),
                rs.getString("batch_code"),
                rs.getString("unit_name"),
                rs.getString("unit_credit_code"),
                rs.getString("unit_address"),
                rs.getString("position"),
                rs.getString("enterprise_mentor"),
                rs.getString("mentor_phone"),
                (Long) rs.getObject("parent_consent_file_id"),
                rs.getString("teacher_status"),
                rs.getString("college_status"),
                rs.getString("final_status"),
                rs.getString("teacher_comment"),
                rs.getString("college_comment"),
                (Long) rs.getObject("letter_id"),
                rs.getString("letter_no"),
                rs.getString("generate_mode"),
                rs.getString("receive_status"),
                rs.getTimestamp("create_time").toLocalDateTime()
        );
    }

    private String normalizeComment(String comment) {
        return comment == null ? "" : comment.trim();
    }

    private String sanitize(String value) {
        return value.replaceAll("[^A-Za-z0-9]", "");
    }

    private Object[] concat(Object[] first, Object[] second) {
        Object[] result = new Object[first.length + second.length];
        System.arraycopy(first, 0, result, 0, first.length);
        System.arraycopy(second, 0, result, first.length, second.length);
        return result;
    }
}
