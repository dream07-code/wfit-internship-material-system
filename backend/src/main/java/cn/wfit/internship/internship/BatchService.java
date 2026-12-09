package cn.wfit.internship.internship;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.common.audit.OperationLogService;
import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.internship.dto.BatchCreateRequest;
import cn.wfit.internship.internship.dto.BatchResponse;
import cn.wfit.internship.internship.dto.BatchUpdateRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
public class BatchService {

    private static final List<String> ALLOWED_STATUS = List.of("DRAFT", "OPEN", "CLOSED", "ARCHIVED");

    private final JdbcTemplate jdbcTemplate;

    public BatchService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public BatchResponse create(BatchCreateRequest request, CurrentUser currentUser) {
        validateWindow(request.openAt(), request.closeAt());
        assertDeptScope(request.deptId(), currentUser);

        List<Long> duplicates = jdbcTemplate.queryForList(
                "SELECT id FROM intern_batch WHERE batch_code = ? AND is_deleted = 0",
                Long.class,
                request.batchCode()
        );
        if (!duplicates.isEmpty()) {
            throw new AppException(ApiResponse.CONFLICT, "duplicate batch code");
        }

        String status = request.closeAt() != null && request.closeAt().isBefore(LocalDateTime.now())
                ? "CLOSED"
                : "DRAFT";

        jdbcTemplate.update(
                """
                INSERT INTO intern_batch
                    (batch_code, batch_name, academic_year, semester, open_at, close_at,
                     allow_late_submission, status, rule_config, dept_id,
                     create_time, update_time, created_by, updated_by, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, ?, ?, 0, 0)
                """,
                request.batchCode(),
                request.batchName(),
                request.academicYear(),
                request.semester(),
                request.openAt(),
                request.closeAt(),
                Boolean.TRUE.equals(request.allowLateSubmission()),
                status,
                request.ruleConfig(),
                request.deptId(),
                currentUser.id(),
                currentUser.id()
        );

        Long batchId = jdbcTemplate.queryForObject(
                "SELECT id FROM intern_batch WHERE batch_code = ? AND is_deleted = 0 ORDER BY id DESC LIMIT 1",
                Long.class,
                request.batchCode()
        );
        cn.wfit.internship.common.audit.OperationLogService.record(
                jdbcTemplate, currentUser.id(), "BATCH_CREATE", "BATCH", batchId, null, request);
        return find(batchId);
    }

    public BatchResponse update(Long batchId, BatchUpdateRequest request, CurrentUser currentUser) {
        BatchResponse existing = find(batchId);
        if (existing == null) {
            throw new AppException(ApiResponse.NOT_FOUND, "batch not found");
        }
        assertDeptScope(existing.deptId(), currentUser);

        LocalDateTime openAt = request.openAt() == null ? existing.openAt() : request.openAt();
        LocalDateTime closeAt = request.closeAt() == null ? existing.closeAt() : request.closeAt();
        validateWindow(openAt, closeAt);

        if (request.status() != null && !ALLOWED_STATUS.contains(request.status())) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "invalid batch status");
        }

        jdbcTemplate.update(
                """
                UPDATE intern_batch
                SET batch_name = COALESCE(?, batch_name),
                    open_at = COALESCE(?, open_at),
                    close_at = COALESCE(?, close_at),
                    allow_late_submission = COALESCE(?, allow_late_submission),
                    status = COALESCE(?, status),
                    dept_id = COALESCE(?, dept_id),
                    rule_config = COALESCE(?, rule_config),
                    update_time = CURRENT_TIMESTAMP,
                    updated_by = ?
                WHERE id = ? AND is_deleted = 0
                """,
                request.batchName(),
                request.openAt(),
                request.closeAt(),
                request.allowLateSubmission(),
                request.status(),
                request.deptId(),
                request.ruleConfig(),
                currentUser.id(),
                batchId
        );
        OperationLogService.record(
                jdbcTemplate, currentUser.id(), "BATCH_UPDATE", "BATCH", batchId, existing, request);
        return find(batchId);
    }

    public PageResponse<BatchResponse> list(int page, int pageSize, CurrentUser currentUser) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 200);

        String scopeSql;
        Object[] scopeArgs;
        if ("COLLEGE_ADMIN".equals(currentUser.primaryRole())) {
            scopeSql = " AND (b.dept_id IS NULL OR b.dept_id = ?)";
            scopeArgs = new Object[]{currentUser.managedDeptId()};
        } else if ("SCHOOL_ADMIN".equals(currentUser.primaryRole())) {
            scopeSql = "";
            scopeArgs = new Object[]{};
        } else {
            scopeSql = " AND 1 = 0";
            scopeArgs = new Object[]{};
        }

        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM intern_batch b WHERE b.is_deleted = 0" + scopeSql,
                Long.class,
                scopeArgs
        );

        List<BatchResponse> items = jdbcTemplate.query(
                """
                SELECT b.id, b.batch_code, b.batch_name, b.academic_year, b.semester,
                       b.open_at, b.close_at, b.allow_late_submission, b.status,
                       b.dept_id, d.dept_name, b.rule_config
                FROM intern_batch b
                LEFT JOIN sys_dept d ON d.id = b.dept_id AND d.is_deleted = 0
                WHERE b.is_deleted = 0
                """ + scopeSql + " " + """
                ORDER BY b.open_at DESC, b.id DESC
                LIMIT ? OFFSET ?
                """,
                (rs, rowNum) -> new BatchResponse(
                        rs.getLong("id"),
                        rs.getString("batch_code"),
                        rs.getString("batch_name"),
                        rs.getString("academic_year"),
                        rs.getString("semester"),
                        rs.getTimestamp("open_at") == null ? null : rs.getTimestamp("open_at").toLocalDateTime(),
                        rs.getTimestamp("close_at") == null ? null : rs.getTimestamp("close_at").toLocalDateTime(),
                        rs.getBoolean("allow_late_submission"),
                        rs.getString("status"),
                        (Long) rs.getObject("dept_id"),
                        rs.getString("dept_name"),
                        rs.getString("rule_config")
                ),
                appendArgs(scopeArgs, safeSize, (safePage - 1) * safeSize)
        );

        return PageResponse.of(items, total == null ? 0 : total, safePage, safeSize);
    }

    public BatchResponse find(Long batchId) {
        if (batchId == null) {
            return null;
        }
        List<BatchResponse> batches = jdbcTemplate.query(
                """
                SELECT b.id, b.batch_code, b.batch_name, b.academic_year, b.semester,
                       b.open_at, b.close_at, b.allow_late_submission, b.status,
                       b.dept_id, d.dept_name, b.rule_config
                FROM intern_batch b
                LEFT JOIN sys_dept d ON d.id = b.dept_id AND d.is_deleted = 0
                WHERE b.id = ? AND b.is_deleted = 0
                """,
                (rs, rowNum) -> new BatchResponse(
                        rs.getLong("id"),
                        rs.getString("batch_code"),
                        rs.getString("batch_name"),
                        rs.getString("academic_year"),
                        rs.getString("semester"),
                        rs.getTimestamp("open_at") == null ? null : rs.getTimestamp("open_at").toLocalDateTime(),
                        rs.getTimestamp("close_at") == null ? null : rs.getTimestamp("close_at").toLocalDateTime(),
                        rs.getBoolean("allow_late_submission"),
                        rs.getString("status"),
                        (Long) rs.getObject("dept_id"),
                        rs.getString("dept_name"),
                        rs.getString("rule_config")
                ),
                batchId
        );
        return batches.isEmpty() ? null : batches.get(0);
    }

    public void assertMaterialConfigAllowed(Long batchId) {
        BatchResponse batch = find(batchId);
        if (batch == null) {
            throw new AppException(ApiResponse.NOT_FOUND, "batch not found");
        }
        boolean closedByStatus = "CLOSED".equalsIgnoreCase(batch.status())
                || "ARCHIVED".equalsIgnoreCase(batch.status());
        boolean closedByTime = batch.closeAt() != null && batch.closeAt().isBefore(LocalDateTime.now());
        if (closedByStatus || closedByTime) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "batch is closed");
        }
    }

    private Object[] appendArgs(Object[] args, int limit, int offset) {
        Object[] result = new Object[args.length + 2];
        System.arraycopy(args, 0, result, 0, args.length);
        result[args.length] = limit;
        result[args.length + 1] = offset;
        return result;
    }

    private void validateWindow(LocalDateTime openAt, LocalDateTime closeAt) {
        if (openAt == null || closeAt == null) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "openAt and closeAt are required");
        }
        if (!openAt.isBefore(closeAt)) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "closeAt must be after openAt");
        }
    }

    private void assertDeptScope(Long deptId, CurrentUser currentUser) {
        if ("COLLEGE_ADMIN".equals(currentUser.primaryRole())) {
            if (currentUser.managedDeptId() == null
                    || (deptId != null && !currentUser.managedDeptId().equals(deptId))) {
                throw new AppException(ApiResponse.FORBIDDEN, "access denied for current data scope");
            }
        } else if (!"SCHOOL_ADMIN".equals(currentUser.primaryRole())) {
            throw new AppException(ApiResponse.FORBIDDEN, "access denied for current data scope");
        }
    }
}
