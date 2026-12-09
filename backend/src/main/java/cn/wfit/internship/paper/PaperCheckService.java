package cn.wfit.internship.paper;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.auth.DataScopeGuard;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.material.SubmissionService;
import cn.wfit.internship.material.SubmissionState;
import cn.wfit.internship.material.SubmissionStateMachine;
import cn.wfit.internship.material.dto.AuditQueueResponse;
import cn.wfit.internship.material.dto.MaterialTypeConfigDto;
import cn.wfit.internship.material.dto.SubmissionResponse;
import cn.wfit.internship.message.NoticeService;
import cn.wfit.internship.paper.dto.ArchiveResponse;
import cn.wfit.internship.paper.dto.ArchiveZipRequest;
import cn.wfit.internship.paper.dto.PaperCheckRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class PaperCheckService {

    private static final DateTimeFormatter ARCHIVE_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final SubmissionService submissionService;
    private final SubmissionStateMachine stateMachine;
    private final DataScopeGuard dataScopeGuard;
    private final NoticeService noticeService;

    public PaperCheckService(
            JdbcTemplate jdbcTemplate,
            ObjectMapper objectMapper,
            SubmissionService submissionService,
            SubmissionStateMachine stateMachine,
            DataScopeGuard dataScopeGuard,
            NoticeService noticeService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
        this.submissionService = submissionService;
        this.stateMachine = stateMachine;
        this.dataScopeGuard = dataScopeGuard;
        this.noticeService = noticeService;
    }

    public PageResponse<AuditQueueResponse> listPending(int page, int pageSize, CurrentUser currentUser) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 200);
        assertArchiveAccess(currentUser);
        String scopeSql;
        Object[] scopeArgs;
        switch (currentUser.primaryRole()) {
            case "COLLEGE_ADMIN" -> {
                scopeSql = " AND u.dept_id = ?";
                scopeArgs = new Object[]{currentUser.managedDeptId()};
            }
            case "SCHOOL_ADMIN" -> {
                scopeSql = "";
                scopeArgs = new Object[]{};
            }
            default -> throw new AppException(ApiResponse.FORBIDDEN,
                    "current role cannot check paper materials");
        }

        Long total = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM material_submission s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                WHERE s.is_deleted = 0
                  AND s.status = 'PENDING_PAPER_CHECK'
                """ + scopeSql,
                Long.class,
                scopeArgs
        );

        Object[] listArgs = new Object[scopeArgs.length + 2];
        System.arraycopy(scopeArgs, 0, listArgs, 0, scopeArgs.length);
        listArgs[scopeArgs.length] = safeSize;
        listArgs[scopeArgs.length + 1] = (safePage - 1) * safeSize;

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
                  AND s.status = 'PENDING_PAPER_CHECK'
                """ + scopeSql + " " + """
                ORDER BY s.update_time DESC, s.id DESC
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

    @Transactional
    public SubmissionResponse check(Long submissionId, PaperCheckRequest request, CurrentUser currentUser) {
        SubmissionResponse submission = submissionService.find(submissionId);
        if (submission == null) {
            throw new AppException(ApiResponse.NOT_FOUND, "submission not found");
        }
        SubmissionState from = SubmissionState.valueOf(submission.status());
        if (from != SubmissionState.PENDING_PAPER_CHECK) {
            throw new AppException(ApiResponse.CONFLICT, "submission is not pending paper check");
        }
        if (submission.currentVersionNo() == null
                || submission.currentVersionNo().longValue() != request.expectedVersion()) {
            throw new AppException(ApiResponse.CONFLICT, "submission version has changed");
        }
        assertArchiveAccess(currentUser);
        if ("COLLEGE_ADMIN".equals(currentUser.primaryRole())) {
            dataScopeGuard.assertStudentAccess(currentUser, submission.studentId());
        }

        String checkResult = request.checkResult().trim().toUpperCase(Locale.ROOT);
        if (!List.of("MATCH", "MISMATCH").contains(checkResult)) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "checkResult must be MATCH or MISMATCH");
        }
        if ("MISMATCH".equals(checkResult)
                && (request.correctionNote() == null || request.correctionNote().isBlank())) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "correctionNote is required for paper mismatch");
        }

        MaterialTypeConfigDto config = deserializeRule(submission.ruleSnapshot());
        if (!Boolean.TRUE.equals(config.requirePaperCheck())) {
            throw new AppException(ApiResponse.CONFLICT, "material does not require paper check");
        }

        SubmissionState to = "MATCH".equals(checkResult)
                ? SubmissionState.ARCHIVED
                : SubmissionState.PAPER_MISMATCH;
        if (!stateMachine.canTransition(from, to, config)) {
            throw new AppException(ApiResponse.CONFLICT, "invalid submission state transition");
        }

        String archiveNo = "MATCH".equals(checkResult) ? generateArchiveNo() : null;
        int updated = jdbcTemplate.update(
                """
                UPDATE material_submission
                SET status = ?, paper_status = ?, paper_checked_by = ?, paper_checked_at = CURRENT_TIMESTAMP,
                    archive_no = CASE WHEN ? IS NULL THEN archive_no ELSE ? END,
                    archived_at = CASE WHEN ? = 'ARCHIVED' THEN CURRENT_TIMESTAMP ELSE archived_at END,
                    update_time = CURRENT_TIMESTAMP, updated_by = ?
                WHERE id = ? AND is_deleted = 0
                  AND status = ? AND current_version_no = ?
                """,
                to.name(),
                checkResult,
                currentUser.id(),
                archiveNo,
                archiveNo,
                to.name(),
                currentUser.id(),
                submissionId,
                from.name(),
                request.expectedVersion()
        );
        if (updated != 1) {
            throw new AppException(ApiResponse.CONFLICT, "submission version has changed");
        }

        jdbcTemplate.update(
                """
                INSERT INTO paper_check_record
                    (submission_id, check_result, checker_id, checked_at, correction_note,
                     create_time, update_time, is_deleted, version)
                VALUES (?, ?, ?, CURRENT_TIMESTAMP, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                submissionId,
                checkResult,
                currentUser.id(),
                request.correctionNote() == null ? "" : request.correctionNote().trim()
        );

        jdbcTemplate.update(
                """
                INSERT INTO material_audit_log
                    (submission_id, version_no, auditor_id, auditor_role, action, comment_text,
                     from_status, to_status, audited_at, create_time, update_time, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                submissionId,
                submission.currentVersionNo(),
                currentUser.id(),
                currentUser.primaryRole(),
                "PAPER_CHECK",
                request.correctionNote() == null ? "" : request.correctionNote().trim(),
                from.name(),
                to.name()
        );

        noticeService.create(
                submission.studentId(),
                to == SubmissionState.ARCHIVED ? "MATERIAL_ARCHIVED" : "PAPER_MISMATCH",
                to == SubmissionState.ARCHIVED ? "实习材料已归档" : "纸质材料核对不一致",
                to == SubmissionState.ARCHIVED
                        ? "纸质材料核对通过，归档编号：" + archiveNo
                        : "纸质材料核对不一致，请根据意见补正：" + request.correctionNote(),
                "SUBMISSION",
                submission.id(),
                "/materials/" + submission.id(),
                currentUser.id()
        );

        return submissionService.find(submissionId);
    }

    public PageResponse<ArchiveResponse> listArchived(int page, int pageSize, Long batchId, CurrentUser currentUser) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 200);
        assertArchiveAccess(currentUser);
        String scopeSql;
        Object[] scopeArgs;
        switch (currentUser.primaryRole()) {
            case "COLLEGE_ADMIN" -> {
                scopeSql = " AND u.dept_id = ?";
                scopeArgs = new Object[]{currentUser.managedDeptId()};
            }
            case "SCHOOL_ADMIN" -> {
                scopeSql = "";
                scopeArgs = new Object[]{};
            }
            default -> throw new AppException(ApiResponse.FORBIDDEN,
                    "current role cannot view archive");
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
                FROM material_submission s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                WHERE s.is_deleted = 0
                  AND s.status = 'ARCHIVED'
                """ + scopeSql + batchSql,
                Long.class,
                countArgs
        );

        Object[] listArgs = new Object[countArgs.length + 2];
        System.arraycopy(countArgs, 0, listArgs, 0, countArgs.length);
        listArgs[countArgs.length] = safeSize;
        listArgs[countArgs.length + 1] = (safePage - 1) * safeSize;

        List<ArchiveResponse> items = jdbcTemplate.query(
                """
                SELECT s.id, s.batch_id, b.batch_code, s.student_id, u.real_name AS student_name,
                       u.student_no, s.material_type_id, m.material_code, s.current_version_no,
                       s.status, s.archive_no, s.archived_at
                FROM material_submission s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                LEFT JOIN intern_batch b ON b.id = s.batch_id AND b.is_deleted = 0
                LEFT JOIN material_type_config m ON m.id = s.material_type_id AND m.is_deleted = 0
                WHERE s.is_deleted = 0
                  AND s.status = 'ARCHIVED'
                """ + scopeSql + batchSql + " " + """
                ORDER BY s.archived_at DESC, s.id DESC
                LIMIT ? OFFSET ?
                """,
                (rs, rowNum) -> new ArchiveResponse(
                        rs.getLong("id"),
                        rs.getLong("batch_id"),
                        rs.getString("batch_code"),
                        rs.getLong("student_id"),
                        rs.getString("student_name"),
                        rs.getString("student_no"),
                        rs.getLong("material_type_id"),
                        rs.getString("material_code"),
                        rs.getInt("current_version_no"),
                        rs.getString("status"),
                        rs.getString("archive_no"),
                        rs.getTimestamp("archived_at") == null
                                ? null
                                : rs.getTimestamp("archived_at").toLocalDateTime()
                ),
                listArgs
        );
        return PageResponse.of(items, total == null ? 0 : total, safePage, safeSize);
    }

    public void writeZip(ArchiveZipRequest request, OutputStream output, CurrentUser currentUser) throws IOException {
        assertArchiveAccess(currentUser);
        List<Long> ids = request.submissionIds();
        if (ids.isEmpty()) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "submissionIds is required");
        }

        List<Long> validatedIds = jdbcTemplate.queryForList(
                """
                SELECT s.id
                FROM material_submission s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                WHERE s.is_deleted = 0
                  AND s.status = 'ARCHIVED'
                  AND s.id IN (""" + String.join(",", java.util.Collections.nCopies(ids.size(), "?")) + ")"
                + ("COLLEGE_ADMIN".equals(currentUser.primaryRole())
                        ? " AND u.dept_id = ?"
                        : ""),
                Long.class,
                appendScopeArgs(ids, currentUser)
        );
        if (validatedIds.size() != ids.size()) {
            throw new AppException(ApiResponse.FORBIDDEN, "some submissions are not accessible");
        }

        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            for (Long submissionId : ids) {
                List<Long> fileIds = jdbcTemplate.queryForList(
                        """
                        SELECT CAST(file_id AS UNSIGNED)
                        FROM (
                            SELECT TRIM(SUBSTRING_INDEX(SUBSTRING_INDEX(attachment_file_ids, ',', n.n), ',', -1)) AS file_id
                            FROM material_submission
                            CROSS JOIN (SELECT 1 AS n UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5) n
                            WHERE id = ? AND attachment_file_ids IS NOT NULL AND attachment_file_ids <> ''
                        ) files
                        WHERE file_id IS NOT NULL AND file_id <> ''
                        """,
                        Long.class,
                        submissionId
                );
                for (Long fileId : fileIds) {
                    List<String> rows = jdbcTemplate.queryForList(
                            """
                            SELECT CONCAT(storage_path, '||', original_name)
                            FROM material_file
                            WHERE id = ? AND is_deleted = 0
                            """,
                            String.class,
                            fileId
                    );
                    if (rows.isEmpty()) {
                        continue;
                    }
                    String[] parts = rows.get(0).split("\\|\\|", 2);
                    Path path = Path.of(parts[0]);
                    if (!Files.exists(path)) {
                        continue;
                    }
                    zip.putNextEntry(new ZipEntry(submissionId + "/" + parts[1]));
                    Files.copy(path, zip);
                    zip.closeEntry();
                }
            }
        }
    }

    private String generateArchiveNo() {
        return "WFIT-" + LocalDateTime.now().format(ARCHIVE_DATE) + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
    }

    private void assertArchiveAccess(CurrentUser currentUser) {
        if (!"COLLEGE_ADMIN".equals(currentUser.primaryRole())
                && !"SCHOOL_ADMIN".equals(currentUser.primaryRole())) {
            throw new AppException(ApiResponse.FORBIDDEN, "current role cannot access archive");
        }
    }

    private MaterialTypeConfigDto deserializeRule(String ruleSnapshot) {
        try {
            return objectMapper.readValue(ruleSnapshot, MaterialTypeConfigDto.class);
        } catch (Exception exception) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "invalid material rule snapshot", exception);
        }
    }

    private Object[] appendScopeArgs(List<Long> ids, CurrentUser currentUser) {
        List<Object> args = new ArrayList<>(ids);
        if ("COLLEGE_ADMIN".equals(currentUser.primaryRole())) {
            args.add(currentUser.managedDeptId());
        }
        return args.toArray();
    }
}