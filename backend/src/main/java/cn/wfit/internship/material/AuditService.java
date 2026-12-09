package cn.wfit.internship.material;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.auth.DataScopeGuard;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.material.dto.AuditDecisionRequest;
import cn.wfit.internship.material.dto.AuditQueueResponse;
import cn.wfit.internship.material.dto.BatchAuditFailure;
import cn.wfit.internship.material.dto.BatchAuditItem;
import cn.wfit.internship.material.dto.BatchAuditRequest;
import cn.wfit.internship.material.dto.BatchAuditResponse;
import cn.wfit.internship.material.dto.MaterialTypeConfigDto;
import cn.wfit.internship.material.dto.SubmissionResponse;
import cn.wfit.internship.message.NoticeService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.List;

@Service
public class AuditService {

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final SubmissionService submissionService;
    private final SubmissionStateMachine stateMachine;
    private final DataScopeGuard dataScopeGuard;
    private final NoticeService noticeService;
    private final TransactionTemplate transactionTemplate;

    public AuditService(
            JdbcTemplate jdbcTemplate,
            ObjectMapper objectMapper,
            SubmissionService submissionService,
            SubmissionStateMachine stateMachine,
            DataScopeGuard dataScopeGuard,
            NoticeService noticeService,
            PlatformTransactionManager transactionManager
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
        this.submissionService = submissionService;
        this.stateMachine = stateMachine;
        this.dataScopeGuard = dataScopeGuard;
        this.noticeService = noticeService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public PageResponse<AuditQueueResponse> listPending(int page, int pageSize,
                                                        CurrentUser currentUser) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 200);

        String status;
        String scopeSql;
        Object[] scopeArgs;
        switch (currentUser.primaryRole()) {
            case "TEACHER" -> {
                status = "PENDING_TEACHER";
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
                status = "PENDING_COLLEGE";
                scopeSql = " AND u.dept_id = ?";
                scopeArgs = new Object[]{currentUser.managedDeptId()};
            }
            case "SCHOOL_ADMIN" -> {
                status = null;
                scopeSql = "";
                scopeArgs = new Object[]{};
            }
            default -> throw new AppException(ApiResponse.FORBIDDEN,
                    "current role cannot view audit queue");
        }

        String statusSql = status == null ? "" : " AND s.status = ?";
        Object[] countArgs;
        if (status == null) {
            countArgs = scopeArgs;
        } else {
            countArgs = new Object[scopeArgs.length + 1];
            countArgs[0] = status;
            System.arraycopy(scopeArgs, 0, countArgs, 1, scopeArgs.length);
        }

        Long total = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM material_submission s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                WHERE s.is_deleted = 0
                AND s.status IN ('PENDING_TEACHER', 'PENDING_COLLEGE')
                """ + statusSql + scopeSql,
                Long.class,
                countArgs
        );

        Object[] listArgs = new Object[countArgs.length + 2];
        System.arraycopy(countArgs, 0, listArgs, 0, countArgs.length);
        listArgs[countArgs.length] = safeSize;
        listArgs[countArgs.length + 1] = (safePage - 1) * safeSize;

        List<AuditQueueResponse> items = jdbcTemplate.query(
                """
                SELECT s.id, s.batch_id, b.batch_code, s.student_id, u.real_name AS student_name,
                       u.student_no, s.material_type_id, m.material_code, s.content_json,
                       s.status, s.current_version_no, s.submitted_at
                FROM material_submission s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                LEFT JOIN intern_batch b ON b.id = s.batch_id AND b.is_deleted = 0
                LEFT JOIN material_type_config m ON m.id = s.material_type_id AND m.is_deleted = 0
                WHERE s.is_deleted = 0
                AND s.status IN ('PENDING_TEACHER', 'PENDING_COLLEGE')
                """ + statusSql + scopeSql + " " + """
                ORDER BY s.submitted_at, s.id
                LIMIT ? OFFSET ?
                """,
                (rs, rowNum) -> new AuditQueueResponse(
                        rs.getLong("id"),
                        rs.getLong("batch_id"),
                        rs.getString("batch_code"),
                        rs.getLong("student_id"),
                        rs.getString("student_name"),
                        rs.getString("student_no"),
                        rs.getLong("material_type_id"),
                        rs.getString("material_code"),
                        rs.getString("content_json"),
                        rs.getString("status"),
                        rs.getInt("current_version_no"),
                        rs.getTimestamp("submitted_at") == null
                                ? null
                                : rs.getTimestamp("submitted_at").toString()
                ),
                listArgs
        );
        return PageResponse.of(items, total == null ? 0 : total, safePage, safeSize);
    }

    @org.springframework.transaction.annotation.Transactional
    public SubmissionResponse approve(Long submissionId, AuditDecisionRequest request,
                                      CurrentUser currentUser) {
        return approveInternal(submissionId, request, currentUser);
    }

    @org.springframework.transaction.annotation.Transactional
    public SubmissionResponse returnSubmission(Long submissionId, AuditDecisionRequest request,
                                               CurrentUser currentUser) {
        SubmissionResponse submission = submissionService.find(submissionId);
        assertAuditor(submission, currentUser);
        assertExpectedVersion(submission, request.expectedVersion());

        if (request.reason() == null || request.reason().isBlank()) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "return reason is required");
        }

        SubmissionState from = SubmissionState.valueOf(submission.status());
        SubmissionState to = switch (from) {
            case PENDING_TEACHER -> SubmissionState.RETURNED_BY_TEACHER;
            case PENDING_COLLEGE -> SubmissionState.RETURNED_BY_COLLEGE;
            default -> throw new AppException(ApiResponse.CONFLICT,
                    "submission cannot be returned from current status");
        };

        updateStatus(submissionId, from, to, request.expectedVersion(), currentUser);
        insertAuditLog(submission, from, to, "RETURN", request.reason(), currentUser);
        noticeService.create(
                submission.studentId(),
                "MATERIAL_RETURNED",
                "实习材料被退回",
                request.reason(),
                "SUBMISSION",
                submissionId,
                "/materials/" + submissionId,
                currentUser.id()
        );
        return submissionService.find(submissionId);
    }

    public BatchAuditResponse batchApprove(BatchAuditRequest request, CurrentUser currentUser) {
        if (request.items() == null || request.items().isEmpty()) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "items is required");
        }

        List<BatchAuditFailure> validationFailures = new ArrayList<>();
        List<Long> approvableIds = new ArrayList<>();
        for (BatchAuditItem item : request.items()) {
            try {
                SubmissionResponse submission = submissionService.find(item.submissionId());
                assertAuditor(submission, currentUser);
                assertExpectedVersion(submission, item.expectedVersion());
                SubmissionState from = SubmissionState.valueOf(submission.status());
                MaterialTypeConfigDto config = deserializeRule(submission.ruleSnapshot());
                SubmissionState to = determineTarget(from, config);
                if (!stateMachine.canTransition(from, to, config)) {
                    throw new AppException(ApiResponse.CONFLICT,
                            "invalid submission state transition");
                }
                approvableIds.add(item.submissionId());
            } catch (AppException exception) {
                validationFailures.add(new BatchAuditFailure(item.submissionId(), exception.getMessage()));
            }
        }

        if (!validationFailures.isEmpty()) {
            return new BatchAuditResponse(List.of(), validationFailures);
        }

        List<Long> approvedIds = new ArrayList<>();
        try {
            transactionTemplate.execute(status -> {
                for (Long submissionId : approvableIds) {
                    BatchAuditItem item = request.items().stream()
                            .filter(candidate -> submissionId.equals(candidate.submissionId()))
                            .findFirst()
                            .orElseThrow();
                    approveInternal(submissionId,
                            new AuditDecisionRequest(item.expectedVersion(), null),
                            currentUser);
                    approvedIds.add(submissionId);
                }
                return null;
            });
        } catch (AppException exception) {
            return new BatchAuditResponse(List.of(),
                    List.of(new BatchAuditFailure(null, exception.getMessage())));
        }
        return new BatchAuditResponse(approvedIds, List.of());
    }

    private SubmissionResponse approveInternal(Long submissionId, AuditDecisionRequest request,
                                               CurrentUser currentUser) {
        SubmissionResponse submission = submissionService.find(submissionId);
        assertAuditor(submission, currentUser);
        assertExpectedVersion(submission, request.expectedVersion());

        SubmissionState from = SubmissionState.valueOf(submission.status());
        MaterialTypeConfigDto config = deserializeRule(submission.ruleSnapshot());
        SubmissionState to = determineTarget(from, config);
        if (!stateMachine.canTransition(from, to, config)) {
            throw new AppException(ApiResponse.CONFLICT, "invalid submission state transition");
        }

        updateStatus(submissionId, from, to, request.expectedVersion(), currentUser);
        insertAuditLog(submission, from, to, "APPROVE",
                request.reason() == null ? "" : request.reason().trim(), currentUser);
        notifyNextReviewers(submission, to, currentUser);
        return submissionService.find(submissionId);
    }

    private void assertAuditor(SubmissionResponse submission, CurrentUser currentUser) {
        if (submission == null) {
            throw new AppException(ApiResponse.NOT_FOUND, "submission not found");
        }
        SubmissionState state = SubmissionState.valueOf(submission.status());
        switch (currentUser.primaryRole()) {
            case "TEACHER" -> {
                if (state != SubmissionState.PENDING_TEACHER) {
                    throw new AppException(ApiResponse.CONFLICT,
                            "submission is not pending teacher review");
                }
                dataScopeGuard.assertStudentAccess(currentUser, submission.studentId());
            }
            case "COLLEGE_ADMIN" -> {
                if (state != SubmissionState.PENDING_COLLEGE) {
                    throw new AppException(ApiResponse.CONFLICT,
                            "submission is not pending college review");
                }
                dataScopeGuard.assertStudentAccess(currentUser, submission.studentId());
            }
            default -> throw new AppException(ApiResponse.FORBIDDEN,
                    "current role cannot audit submissions");
        }
    }

    private void assertExpectedVersion(SubmissionResponse submission, long expectedVersion) {
        if (submission.currentVersionNo() == null
                || submission.currentVersionNo().longValue() != expectedVersion) {
            throw new AppException(ApiResponse.CONFLICT, "submission version has changed");
        }
    }

    private SubmissionState determineTarget(SubmissionState from, MaterialTypeConfigDto config) {
        boolean requireCollegeReview = Boolean.TRUE.equals(config.requireCollegeReview());
        boolean requirePaperCheck = Boolean.TRUE.equals(config.requirePaperCheck());
        return switch (from) {
            case PENDING_TEACHER -> {
                if (requireCollegeReview) {
                    yield SubmissionState.PENDING_COLLEGE;
                }
                yield requirePaperCheck
                        ? SubmissionState.PENDING_PAPER_CHECK
                        : SubmissionState.ARCHIVED;
            }
            case PENDING_COLLEGE -> requirePaperCheck
                    ? SubmissionState.PENDING_PAPER_CHECK
                    : SubmissionState.ARCHIVED;
            default -> throw new AppException(ApiResponse.CONFLICT,
                    "submission is not pending review");
        };
    }

    private void updateStatus(Long submissionId, SubmissionState from, SubmissionState to,
                              long expectedVersion, CurrentUser currentUser) {
        int updated = jdbcTemplate.update(
                """
                UPDATE material_submission
                SET status = ?, update_time = CURRENT_TIMESTAMP, updated_by = ?
                WHERE id = ? AND is_deleted = 0
                  AND status = ? AND current_version_no = ?
                """,
                to.name(),
                currentUser.id(),
                submissionId,
                from.name(),
                expectedVersion
        );
        if (updated != 1) {
            throw new AppException(ApiResponse.CONFLICT, "submission version has changed");
        }
    }

    private void insertAuditLog(SubmissionResponse submission, SubmissionState from,
                                SubmissionState to, String action, String comment,
                                CurrentUser currentUser) {
        jdbcTemplate.update(
                """
                INSERT INTO material_audit_log
                    (submission_id, version_no, auditor_id, auditor_role, action, comment_text,
                     from_status, to_status, audited_at,
                     create_time, update_time, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                submission.id(),
                submission.currentVersionNo(),
                currentUser.id(),
                currentUser.primaryRole(),
                action,
                comment,
                from.name(),
                to.name()
        );
    }

    private void notifyNextReviewers(SubmissionResponse submission, SubmissionState target,
                                     CurrentUser currentUser) {
        if (target == SubmissionState.ARCHIVED) {
            noticeService.create(
                    submission.studentId(),
                    "MATERIAL_ARCHIVED",
                    "实习材料已归档",
                    "材料已通过审核并完成归档。",
                    "SUBMISSION",
                    submission.id(),
                    "/materials/" + submission.id(),
                    currentUser.id()
            );
            return;
        }

        List<Long> collegeAdminIds = findCollegeAdminIds(submission.studentId());
        for (Long receiverId : collegeAdminIds) {
            noticeService.create(
                    receiverId,
                    "MATERIAL_REVIEW",
                    target == SubmissionState.PENDING_COLLEGE
                            ? "有待复核的实习材料"
                            : "有待纸质核对的实习材料",
                    "请处理学生 " + submission.studentId() + " 的实习材料。",
                    "SUBMISSION",
                    submission.id(),
                    "/audits/" + submission.id(),
                    currentUser.id()
            );
        }
    }

    private List<Long> findCollegeAdminIds(Long studentId) {
        Long studentDeptId = jdbcTemplate.queryForObject(
                "SELECT dept_id FROM sys_user WHERE id = ? AND is_deleted = 0",
                Long.class,
                studentId
        );
        if (studentDeptId == null) {
            return jdbcTemplate.queryForList(
                    """
                    SELECT DISTINCT u.id
                    FROM sys_user u
                    JOIN sys_user_role ur ON ur.user_id = u.id AND ur.is_deleted = 0
                    JOIN sys_role r ON r.id = ur.role_id AND r.role_code = 'COLLEGE_ADMIN'
                    WHERE u.is_deleted = 0
                    """,
                    Long.class
            );
        }
        return jdbcTemplate.queryForList(
                """
                SELECT DISTINCT u.id
                FROM sys_user u
                JOIN sys_user_role ur ON ur.user_id = u.id AND ur.is_deleted = 0
                JOIN sys_role r ON r.id = ur.role_id AND r.role_code = 'COLLEGE_ADMIN'
                WHERE u.is_deleted = 0 AND u.dept_id = ?
                """,
                Long.class,
                studentDeptId
        );
    }

    private MaterialTypeConfigDto deserializeRule(String ruleSnapshot) {
        try {
            return objectMapper.readValue(ruleSnapshot, MaterialTypeConfigDto.class);
        } catch (Exception exception) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "invalid material rule snapshot", exception);
        }
    }

    private static class BatchAuditException extends RuntimeException {
        private final List<BatchAuditFailure> failures;

        private BatchAuditException(List<BatchAuditFailure> failures) {
            super("batch audit failed");
            this.failures = List.copyOf(failures);
        }

        private List<BatchAuditFailure> failures() {
            return failures;
        }
    }
}
