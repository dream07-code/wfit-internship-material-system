package cn.wfit.internship.material;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.auth.DataScopeGuard;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.internship.BatchService;
import cn.wfit.internship.internship.dto.BatchResponse;
import cn.wfit.internship.material.dto.MaterialTypeConfigDto;
import cn.wfit.internship.material.dto.SubmissionCreateRequest;
import cn.wfit.internship.material.dto.SubmissionResponse;
import cn.wfit.internship.material.dto.SubmissionUpdateRequest;
import cn.wfit.internship.material.dto.SubmissionVersionResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class SubmissionService {

    private static final Set<String> EDITABLE_STATUSES = Set.of(
            "DRAFT", "RETURNED_BY_TEACHER", "RETURNED_BY_COLLEGE"
    );

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final MaterialTypeService materialTypeService;
    private final BatchService batchService;
    private final SubmissionStateMachine stateMachine;
    private final VersionService versionService;
    private final DataScopeGuard dataScopeGuard;

    public SubmissionService(
            JdbcTemplate jdbcTemplate,
            ObjectMapper objectMapper,
            MaterialTypeService materialTypeService,
            BatchService batchService,
            SubmissionStateMachine stateMachine,
            VersionService versionService,
            DataScopeGuard dataScopeGuard
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
        this.materialTypeService = materialTypeService;
        this.batchService = batchService;
        this.stateMachine = stateMachine;
        this.versionService = versionService;
        this.dataScopeGuard = dataScopeGuard;
    }

    public SubmissionResponse createDraft(SubmissionCreateRequest request, CurrentUser currentUser) {
        if (request.batchId() == null || request.materialTypeId() == null) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "batchId and materialTypeId are required");
        }
        BatchResponse batch = batchService.find(request.batchId());
        if (batch == null) {
            throw new AppException(ApiResponse.NOT_FOUND, "batch not found");
        }
        validateBatchOpen(batch);
        MaterialTypeConfigDto materialType = materialTypeService.find(request.materialTypeId());
        if (materialType == null) {
            throw new AppException(ApiResponse.NOT_FOUND, "material type not found");
        }
        assertSubmitterRole(materialType, currentUser);

        String contentJson = normalizeContent(request.contentJson());
        List<Long> attachmentFileIds = normalizeFileIds(request.attachmentFileIds());
        validateAttachments(attachmentFileIds, currentUser, materialType);

        List<Long> duplicates = jdbcTemplate.queryForList(
                """
                SELECT id FROM material_submission
                WHERE batch_id = ? AND student_id = ? AND material_type_id = ? AND is_deleted = 0
                """,
                Long.class,
                request.batchId(),
                currentUser.id(),
                request.materialTypeId()
        );
        if (!duplicates.isEmpty()) {
            throw new AppException(ApiResponse.CONFLICT, "submission already exists");
        }

        String ruleSnapshot = serialize(materialType);
        jdbcTemplate.update(
                """
                INSERT INTO material_submission
                    (batch_id, student_id, material_type_id, content_json, current_version_no,
                     status, attachment_file_ids, rule_snapshot,
                     create_time, update_time, created_by, updated_by, is_deleted, version)
                VALUES (?, ?, ?, ?, 0, 'DRAFT', ?, ?,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, ?, ?, 0, 0)
                """,
                request.batchId(),
                currentUser.id(),
                request.materialTypeId(),
                contentJson,
                joinFileIds(attachmentFileIds),
                ruleSnapshot,
                currentUser.id(),
                currentUser.id()
        );
        Long submissionId = jdbcTemplate.queryForObject(
                """
                SELECT id FROM material_submission
                WHERE batch_id = ? AND student_id = ? AND material_type_id = ? AND is_deleted = 0
                ORDER BY id DESC LIMIT 1
                """,
                Long.class,
                request.batchId(),
                currentUser.id(),
                request.materialTypeId()
        );
        return find(submissionId);
    }

    public SubmissionResponse updateDraft(Long submissionId, SubmissionUpdateRequest request,
                                          CurrentUser currentUser) {
        SubmissionRow row = findRaw(submissionId);
        assertOwner(row, currentUser);
        if (!EDITABLE_STATUSES.contains(row.status())) {
            throw new AppException(ApiResponse.CONFLICT, "submission is not editable");
        }

        String contentJson = request.contentJson() == null
                ? row.contentJson()
                : normalizeContent(request.contentJson());
        List<Long> attachmentFileIds = request.attachmentFileIds() == null
                ? parseFileIds(row.attachmentFileIds())
                : normalizeFileIds(request.attachmentFileIds());
        MaterialTypeConfigDto updateConfig = deserializeRule(row.ruleSnapshot());
        validateAttachments(attachmentFileIds, currentUser, updateConfig);

        jdbcTemplate.update(
                """
                UPDATE material_submission
                SET content_json = ?, attachment_file_ids = ?, update_time = CURRENT_TIMESTAMP, updated_by = ?
                WHERE id = ? AND is_deleted = 0
                """,
                contentJson,
                joinFileIds(attachmentFileIds),
                currentUser.id(),
                submissionId
        );
        return find(submissionId);
    }

    public SubmissionResponse submit(Long submissionId, SubmissionUpdateRequest request,
                                     CurrentUser currentUser) {
        SubmissionRow row = findRaw(submissionId);
        assertOwner(row, currentUser);
        if (!EDITABLE_STATUSES.contains(row.status())) {
            throw new AppException(ApiResponse.CONFLICT, "submission cannot be submitted from current status");
        }

        String contentJson = request.contentJson() == null
                ? row.contentJson()
                : normalizeContent(request.contentJson());
        List<Long> attachmentFileIds = request.attachmentFileIds() == null
                ? parseFileIds(row.attachmentFileIds())
                : normalizeFileIds(request.attachmentFileIds());

        MaterialTypeConfigDto config = deserializeRule(row.ruleSnapshot());
        validateAttachments(attachmentFileIds, currentUser, config);
        validateFormRules(config, contentJson);
        BatchResponse submitBatch = batchService.find(row.batchId());
        if (submitBatch != null) {
            validateBatchOpen(submitBatch);
        }
        SubmissionState from = SubmissionState.valueOf(row.status());
        SubmissionState to = SubmissionState.PENDING_TEACHER;
        if (!stateMachine.canTransition(from, to, config)) {
            throw new AppException(ApiResponse.CONFLICT, "invalid submission state transition");
        }

        int nextVersion = row.currentVersionNo() + 1;
        versionService.createVersion(submissionId, nextVersion, contentJson,
                attachmentFileIds, currentUser);
        jdbcTemplate.update(
                """
                UPDATE material_submission
                SET content_json = ?, attachment_file_ids = ?, current_version_no = ?,
                    status = ?, submitted_at = CURRENT_TIMESTAMP,
                    update_time = CURRENT_TIMESTAMP, updated_by = ?
                WHERE id = ? AND is_deleted = 0
                """,
                contentJson,
                joinFileIds(attachmentFileIds),
                nextVersion,
                to.name(),
                currentUser.id(),
                submissionId
        );
        jdbcTemplate.update(
                """
                INSERT INTO material_audit_log
                    (submission_id, version_no, auditor_id, auditor_role, action, comment_text,
                     from_status, to_status, audited_at,
                     create_time, update_time, is_deleted, version)
                VALUES (?, ?, ?, ?, 'SUBMIT', NULL, ?, ?, CURRENT_TIMESTAMP,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                submissionId,
                nextVersion,
                currentUser.id(),
                currentUser.primaryRole(),
                from.name(),
                to.name()
        );
        return find(submissionId);
    }

    public cn.wfit.internship.common.api.PageResponse<SubmissionResponse> list(
            int page,
            int pageSize,
            CurrentUser currentUser
    ) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 200);

        String scopeSql;
        Object[] scopeArgs;
        switch (currentUser.primaryRole()) {
            case "STUDENT" -> {
                scopeSql = " AND s.student_id = ?";
                scopeArgs = new Object[]{currentUser.id()};
            }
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
                    "current role cannot view submissions");
        }

        Long total = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM material_submission s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                WHERE s.is_deleted = 0
                """ + scopeSql,
                Long.class,
                scopeArgs
        );

        Object[] listArgs = new Object[scopeArgs.length + 2];
        System.arraycopy(scopeArgs, 0, listArgs, 0, scopeArgs.length);
        listArgs[scopeArgs.length] = safeSize;
        listArgs[scopeArgs.length + 1] = (safePage - 1) * safeSize;

        List<SubmissionResponse> items = jdbcTemplate.query(
                """
                SELECT s.id, s.batch_id, b.batch_code, s.student_id, s.material_type_id,
                       m.material_code, s.content_json, s.status, s.current_version_no,
                       s.attachment_file_ids, s.submitted_at, s.rule_snapshot
                FROM material_submission s
                JOIN sys_user u ON u.id = s.student_id AND u.is_deleted = 0
                LEFT JOIN intern_batch b ON b.id = s.batch_id AND b.is_deleted = 0
                LEFT JOIN material_type_config m ON m.id = s.material_type_id AND m.is_deleted = 0
                WHERE s.is_deleted = 0
                """ + scopeSql + " " + """
                ORDER BY s.update_time DESC, s.id DESC
                LIMIT ? OFFSET ?
                """,
                (rs, rowNum) -> new SubmissionResponse(
                        rs.getLong("id"),
                        rs.getLong("batch_id"),
                        rs.getString("batch_code"),
                        rs.getLong("student_id"),
                        rs.getLong("material_type_id"),
                        rs.getString("material_code"),
                        rs.getString("content_json"),
                        rs.getString("status"),
                        rs.getInt("current_version_no"),
                        rs.getString("attachment_file_ids"),
                        rs.getTimestamp("submitted_at") == null
                                ? null
                                : rs.getTimestamp("submitted_at").toLocalDateTime(),
                        rs.getString("rule_snapshot")
                ),
                listArgs
        );
        return cn.wfit.internship.common.api.PageResponse.of(
                items, total == null ? 0 : total, safePage, safeSize);
    }
    public List<SubmissionVersionResponse> versions(Long submissionId, CurrentUser currentUser) {
        SubmissionRow row = findRaw(submissionId);
        MaterialTypeConfigDto config = deserializeRule(row.ruleSnapshot());
        boolean teacherOwned = "TEACHER".equalsIgnoreCase(config.submitterRole())
                && row.studentId().equals(currentUser.id())
                && "TEACHER".equals(currentUser.primaryRole());
        if (!teacherOwned) {
            dataScopeGuard.assertStudentAccess(currentUser, row.studentId());
        }
        return versionService.listVersions(submissionId);
    }

    public SubmissionResponse find(Long submissionId) {
        SubmissionRow row = findRaw(submissionId);
        if (row == null) {
            return null;
        }
        List<SubmissionResponse> responses = jdbcTemplate.query(
                """
                SELECT s.id, s.batch_id, b.batch_code, s.student_id, s.material_type_id,
                       m.material_code, s.content_json, s.status, s.current_version_no,
                       s.attachment_file_ids, s.submitted_at, s.rule_snapshot
                FROM material_submission s
                LEFT JOIN intern_batch b ON b.id = s.batch_id AND b.is_deleted = 0
                LEFT JOIN material_type_config m ON m.id = s.material_type_id AND m.is_deleted = 0
                WHERE s.id = ? AND s.is_deleted = 0
                """,
                (rs, rowNum) -> new SubmissionResponse(
                        rs.getLong("id"),
                        rs.getLong("batch_id"),
                        rs.getString("batch_code"),
                        rs.getLong("student_id"),
                        rs.getLong("material_type_id"),
                        rs.getString("material_code"),
                        rs.getString("content_json"),
                        rs.getString("status"),
                        rs.getInt("current_version_no"),
                        rs.getString("attachment_file_ids"),
                        rs.getTimestamp("submitted_at") == null
                                ? null
                                : rs.getTimestamp("submitted_at").toLocalDateTime(),
                        rs.getString("rule_snapshot")
                ),
                submissionId
        );
        return responses.isEmpty() ? null : responses.get(0);
    }

    private SubmissionRow findRaw(Long submissionId) {
        if (submissionId == null) {
            throw new AppException(ApiResponse.NOT_FOUND, "submission not found");
        }
        List<SubmissionRow> rows = jdbcTemplate.query(
                """
                SELECT id, batch_id, student_id, material_type_id, content_json,
                       current_version_no, status, attachment_file_ids, rule_snapshot
                FROM material_submission
                WHERE id = ? AND is_deleted = 0
                """,
                (rs, rowNum) -> new SubmissionRow(
                        rs.getLong("id"),
                        rs.getLong("batch_id"),
                        rs.getLong("student_id"),
                        rs.getLong("material_type_id"),
                        rs.getString("content_json"),
                        rs.getInt("current_version_no"),
                        rs.getString("status"),
                        rs.getString("attachment_file_ids"),
                        rs.getString("rule_snapshot")
                ),
                submissionId
        );
        if (rows.isEmpty()) {
            throw new AppException(ApiResponse.NOT_FOUND, "submission not found");
        }
        return rows.get(0);
    }

    private void assertOwner(SubmissionRow row, CurrentUser currentUser) {
        MaterialTypeConfigDto config = deserializeRule(row.ruleSnapshot());
        String expectedRole = config.submitterRole() == null
                ? "STUDENT"
                : config.submitterRole().toUpperCase(Locale.ROOT);
        boolean roleMatches = switch (expectedRole) {
            case "TEACHER" -> "TEACHER".equals(currentUser.primaryRole());
            case "STUDENT" -> "STUDENT".equals(currentUser.primaryRole());
            default -> false;
        };
        if (!roleMatches || !row.studentId().equals(currentUser.id())) {
            throw new AppException(ApiResponse.FORBIDDEN, "access denied for current submission");
        }
    }

    private void assertSubmitterRole(MaterialTypeConfigDto config, CurrentUser currentUser) {
        String expectedRole = config.submitterRole() == null
                ? "STUDENT"
                : config.submitterRole().toUpperCase(Locale.ROOT);
        boolean roleMatches = switch (expectedRole) {
            case "TEACHER" -> "TEACHER".equals(currentUser.primaryRole());
            case "STUDENT" -> "STUDENT".equals(currentUser.primaryRole());
            default -> false;
        };
        if (!roleMatches) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "material must be submitted by " + expectedRole);
        }
    }

    private void validateBatchOpen(BatchResponse batch) {
        LocalDateTime now = LocalDateTime.now();
        boolean beforeOpen = batch.openAt() != null && now.isBefore(batch.openAt());
        boolean afterClose = batch.closeAt() != null && now.isAfter(batch.closeAt());
        if (beforeOpen || (afterClose && !Boolean.TRUE.equals(batch.allowLateSubmission()))) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "submission window is closed");
        }
    }

    private void validateFormRules(MaterialTypeConfigDto config, String contentJson) {
        JsonNode content;
        try {
            content = objectMapper.readTree(contentJson);
        } catch (Exception exception) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "contentJson must be valid JSON");
        }

        collectRequiredFields(config.validationRules(), "validationRules").forEach(field -> {
            JsonNode value = content.get(field);
            if (value == null || value.asText().isBlank()) {
                throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                        "required field is missing: " + field);
            }
        });
        collectRequiredFields(config.formSchema(), "formSchema").forEach(field -> {
            JsonNode value = content.get(field);
            if (value == null || value.asText().isBlank()) {
                throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                        "required field is missing: " + field);
            }
        });
    }

    private List<String> collectRequiredFields(String json, String fieldName) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            JsonNode required = node.has("requiredFields")
                    ? node.get("requiredFields")
                    : node.get("required");
            if (required == null || !required.isArray()) {
                return List.of();
            }
            List<String> fields = new ArrayList<>();
            required.forEach(item -> fields.add(item.asText()));
            return fields;
        } catch (Exception exception) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    fieldName + " must be valid JSON");
        }
    }

    private String normalizeContent(String contentJson) {
        if (contentJson == null || contentJson.isBlank()) {
            return "{}";
        }
        try {
            JsonNode node = objectMapper.readTree(contentJson);
            if (!node.isObject()) {
                throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                        "contentJson must be a JSON object");
            }
            return objectMapper.writeValueAsString(node);
        } catch (AppException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "contentJson must be valid JSON");
        }
    }

    private List<Long> normalizeFileIds(List<Long> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return List.of();
        }
        List<Long> normalized = new ArrayList<>();
        for (Long fileId : fileIds) {
            if (fileId != null && !normalized.contains(fileId)) {
                normalized.add(fileId);
            }
        }
        return List.copyOf(normalized);
    }

    private void validateAttachments(List<Long> fileIds, CurrentUser currentUser,
                                     MaterialTypeConfigDto config) {
        Integer maxFiles = config.maxFileCount() == null ? Integer.MAX_VALUE : config.maxFileCount();
        if (fileIds.size() > maxFiles) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "too many attachments, maximum is " + maxFiles);
        }

        Set<String> allowedExtensions = parseExtensions(config.allowedExtensions());
        for (Long fileId : fileIds) {
            List<String[]> fileRows = jdbcTemplate.query(
                    """
                    SELECT uploader_id, extension FROM material_file
                    WHERE id = ? AND is_deleted = 0
                    """,
                    (rs, rowNum) -> new String[]{String.valueOf(rs.getLong("uploader_id")), rs.getString("extension")},
                    fileId
            );
            if (fileRows.isEmpty() || !currentUser.id().equals(Long.valueOf(fileRows.get(0)[0]))) {
                throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                        "attachment does not belong to current user: " + fileId);
            }
            String extension = fileRows.get(0)[1] == null ? "" : fileRows.get(0)[1].toLowerCase(Locale.ROOT);
            if (!allowedExtensions.isEmpty() && !allowedExtensions.contains(extension)) {
                throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                        "attachment extension is not allowed: " + extension);
            }
        }
    }

    private Set<String> parseExtensions(String allowedExtensions) {
        if (allowedExtensions == null || allowedExtensions.isBlank()) {
            return Set.of();
        }
        Set<String> extensions = new HashSet<>();
        for (String value : allowedExtensions.split(",")) {
            String normalized = value.trim().toLowerCase(Locale.ROOT);
            if (!normalized.isEmpty()) {
                extensions.add(normalized.startsWith(".") ? normalized.substring(1) : normalized);
            }
        }
        return extensions;
    }

    private List<Long> parseFileIds(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        List<Long> ids = new ArrayList<>();
        for (String part : value.split(",")) {
            if (!part.isBlank()) {
                ids.add(Long.valueOf(part.trim()));
            }
        }
        return ids;
    }

    private String joinFileIds(List<Long> fileIds) {
        return fileIds.stream().map(String::valueOf).reduce((a, b) -> a + "," + b).orElse("");
    }

    private String serialize(MaterialTypeConfigDto config) {
        try {
            return objectMapper.writeValueAsString(config);
        } catch (Exception exception) {
            throw new AppException(ApiResponse.INTERNAL_ERROR,
                    "cannot serialize material rule snapshot", exception);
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

    private record SubmissionRow(
            Long id,
            Long batchId,
            Long studentId,
            Long materialTypeId,
            String contentJson,
            int currentVersionNo,
            String status,
            String attachmentFileIds,
            String ruleSnapshot
    ) {
    }
}
