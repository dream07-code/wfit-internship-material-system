package cn.wfit.internship.material;

import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.material.dto.MaterialTypeConfigDto;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class MaterialTypeService {

    private static final Set<String> ALLOWED_INTERN_TYPES = Set.of(
            "ALL", "CENTRALIZED", "DISPERSED", "CENTRALIZED,DISPERSED", "DISPERSED,CENTRALIZED"
    );
    private static final Set<String> ALLOWED_SUBMITTERS = Set.of("STUDENT", "TEACHER");
    private static final Set<String> ALLOWED_STATUS = Set.of("ACTIVE", "DISABLED");

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public MaterialTypeService(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    void seedDefaults() {
        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM material_type_config WHERE is_deleted = 0",
                Long.class
        );
        if (count != null && count > 0) {
            return;
        }

        insertDefault("INTERNSHIP_MANUAL", "实习手册", "支持阶段性周记或完整附件上传", 10, true, true);
        insertDefault("RESEARCH_REPORT", "调研报告", "支持正文在线录入与附件上传", 20, true, true);
        insertDefault("INTERNSHIP_REPORT", "实习报告", "支持结构化字段与正文附件", 30, true, true);
        insertDefault("INTERNSHIP_SUMMARY", "实习总结", "支持结构化总结填报及附件上传", 40, true, true);
        insertDefault("PATROL_FORM", "巡视情况表", "指导教师在线填写巡视记录", 50, false, true);
        insertDefault("DISPERSED_APPLICATION", "分散实习申请书", "分散实习学生前置审批材料", 60, true, true);
        insertDefault("DISPERSED_LETTER", "分散实习介绍信", "申请通过后生成或登记领取", 70, false, false);
    }

    public PageResponse<MaterialTypeConfigDto> list(int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 200);
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM material_type_config WHERE is_deleted = 0",
                Long.class
        );
        List<MaterialTypeConfigDto> items = jdbcTemplate.query(
                """
                SELECT id, material_code, material_name, description, applicable_intern_types,
                       submitter_role, required, require_college_review, require_paper_check,
                       allowed_extensions, max_file_size, max_file_count, form_schema,
                       validation_rules, template_path, deadline_at, sort_order, status
                FROM material_type_config
                WHERE is_deleted = 0
                ORDER BY sort_order, id
                LIMIT ? OFFSET ?
                """,
                (rs, rowNum) -> mapRow(rs),
                safeSize,
                (safePage - 1) * safeSize
        );
        return PageResponse.of(items, total == null ? 0 : total, safePage, safeSize);
    }

    public MaterialTypeConfigDto find(Long id) {
        if (id == null) {
            return null;
        }
        List<MaterialTypeConfigDto> rows = jdbcTemplate.query(
                """
                SELECT id, material_code, material_name, description, applicable_intern_types,
                       submitter_role, required, require_college_review, require_paper_check,
                       allowed_extensions, max_file_size, max_file_count, form_schema,
                       validation_rules, template_path, deadline_at, sort_order, status
                FROM material_type_config
                WHERE id = ? AND is_deleted = 0
                """,
                (rs, rowNum) -> mapRow(rs),
                id
        );
        return rows.isEmpty() ? null : rows.get(0);
    }

    public MaterialTypeConfigDto findByCode(String materialCode) {
        if (materialCode == null || materialCode.isBlank()) {
            return null;
        }
        List<MaterialTypeConfigDto> rows = jdbcTemplate.query(
                """
                SELECT id, material_code, material_name, description, applicable_intern_types,
                       submitter_role, required, require_college_review, require_paper_check,
                       allowed_extensions, max_file_size, max_file_count, form_schema,
                       validation_rules, template_path, deadline_at, sort_order, status
                FROM material_type_config
                WHERE material_code = ? AND is_deleted = 0
                """,
                (rs, rowNum) -> mapRow(rs),
                materialCode.trim().toUpperCase(Locale.ROOT)
        );
        return rows.isEmpty() ? null : rows.get(0);
    }

    public MaterialTypeConfigDto create(MaterialTypeConfigDto request) {
        validate(request);
        String code = normalizeCode(request.materialCode());
        if (findByCode(code) != null) {
            throw new AppException(ApiResponse.CONFLICT, "duplicate material code");
        }

        jdbcTemplate.update(
                """
                INSERT INTO material_type_config
                    (material_code, material_name, description, applicable_intern_types,
                     submitter_role, required, require_college_review, require_paper_check,
                     allowed_extensions, max_file_size, max_file_count, form_schema,
                     validation_rules, template_path, deadline_at, sort_order, status,
                     create_time, update_time, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                code,
                request.materialName(),
                request.description(),
                request.applicableInternTypes(),
                request.submitterRole(),
                Boolean.TRUE.equals(request.required()),
                Boolean.TRUE.equals(request.requireCollegeReview()),
                Boolean.TRUE.equals(request.requirePaperCheck()),
                request.allowedExtensions(),
                request.maxFileSize(),
                request.maxFileCount(),
                request.formSchema(),
                request.validationRules(),
                request.templatePath(),
                request.deadlineAt(),
                request.sortOrder() == null ? 0 : request.sortOrder(),
                request.status()
        );
        Long id = jdbcTemplate.queryForObject(
                "SELECT id FROM material_type_config WHERE material_code = ? AND is_deleted = 0",
                Long.class,
                code
        );
        return find(id);
    }

    public MaterialTypeConfigDto update(Long id, MaterialTypeConfigDto request) {
        MaterialTypeConfigDto existing = find(id);
        if (existing == null) {
            throw new AppException(ApiResponse.NOT_FOUND, "material type not found");
        }
        validateForUpdate(request);

        String code = request.materialCode() == null
                ? existing.materialCode()
                : normalizeCode(request.materialCode());
        if (!code.equalsIgnoreCase(existing.materialCode())) {
            MaterialTypeConfigDto duplicate = findByCode(code);
            if (duplicate != null && !duplicate.id().equals(id)) {
                throw new AppException(ApiResponse.CONFLICT, "duplicate material code");
            }
        }

        jdbcTemplate.update(
                """
                UPDATE material_type_config
                SET material_code = ?,
                    material_name = COALESCE(?, material_name),
                    description = COALESCE(?, description),
                    applicable_intern_types = COALESCE(?, applicable_intern_types),
                    submitter_role = COALESCE(?, submitter_role),
                    required = COALESCE(?, required),
                    require_college_review = COALESCE(?, require_college_review),
                    require_paper_check = COALESCE(?, require_paper_check),
                    allowed_extensions = COALESCE(?, allowed_extensions),
                    max_file_size = COALESCE(?, max_file_size),
                    max_file_count = COALESCE(?, max_file_count),
                    form_schema = COALESCE(?, form_schema),
                    validation_rules = COALESCE(?, validation_rules),
                    template_path = COALESCE(?, template_path),
                    deadline_at = COALESCE(?, deadline_at),
                    sort_order = COALESCE(?, sort_order),
                    status = COALESCE(?, status),
                    update_time = CURRENT_TIMESTAMP
                WHERE id = ? AND is_deleted = 0
                """,
                code,
                request.materialName(),
                request.description(),
                request.applicableInternTypes(),
                request.submitterRole(),
                request.required(),
                request.requireCollegeReview(),
                request.requirePaperCheck(),
                request.allowedExtensions(),
                request.maxFileSize(),
                request.maxFileCount(),
                request.formSchema(),
                request.validationRules(),
                request.templatePath(),
                request.deadlineAt(),
                request.sortOrder(),
                request.status(),
                id
        );
        return find(id);
    }

    private void insertDefault(String code, String name, String description, int sortOrder,
                               boolean requireCollegeReview, boolean requirePaperCheck) {
        jdbcTemplate.update(
                """
                INSERT INTO material_type_config
                    (material_code, material_name, description, applicable_intern_types,
                     submitter_role, required, require_college_review, require_paper_check,
                     allowed_extensions, max_file_size, max_file_count, form_schema,
                     validation_rules, template_path, deadline_at, sort_order, status,
                     create_time, update_time, is_deleted, version)
                VALUES (?, ?, ?, 'ALL', ?, TRUE, ?, ?, '.pdf,.doc,.docx,.jpg,.png',
                        20971520, 5, '{"fields":[]}', '{}', NULL, NULL, ?, 'ACTIVE',
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                code,
                name,
                description,
                "PATROL_FORM".equals(code) ? "TEACHER" : "STUDENT",
                requireCollegeReview,
                requirePaperCheck,
                sortOrder
        );
    }

    private void validate(MaterialTypeConfigDto request) {
        if (request == null
                || request.materialCode() == null || request.materialCode().isBlank()
                || request.materialName() == null || request.materialName().isBlank()) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "materialCode and materialName are required");
        }
        if (request.applicableInternTypes() == null
                || !ALLOWED_INTERN_TYPES.contains(request.applicableInternTypes().toUpperCase(Locale.ROOT))) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "invalid applicableInternTypes");
        }
        if (request.submitterRole() == null
                || !ALLOWED_SUBMITTERS.contains(request.submitterRole().toUpperCase(Locale.ROOT))) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "invalid submitterRole");
        }
        if (request.allowedExtensions() == null || request.allowedExtensions().isBlank()) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "allowedExtensions is required");
        }
        if (request.maxFileSize() == null || request.maxFileSize() <= 0
                || request.maxFileCount() == null || request.maxFileCount() <= 0) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "maxFileSize and maxFileCount must be positive");
        }
        if (request.status() != null && !ALLOWED_STATUS.contains(request.status())) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "invalid material status");
        }
        validateJsonObject(request.formSchema(), "formSchema");
        validateJsonObject(request.validationRules(), "validationRules");
    }

    private void validateForUpdate(MaterialTypeConfigDto request) {
        if (request == null) {
            throw new AppException(ApiResponse.BAD_REQUEST, "request body is required");
        }
        if (request.materialCode() != null && request.materialCode().isBlank()) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "materialCode cannot be blank");
        }
        if (request.applicableInternTypes() != null
                && !ALLOWED_INTERN_TYPES.contains(request.applicableInternTypes().toUpperCase(Locale.ROOT))) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "invalid applicableInternTypes");
        }
        if (request.submitterRole() != null
                && !ALLOWED_SUBMITTERS.contains(request.submitterRole().toUpperCase(Locale.ROOT))) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "invalid submitterRole");
        }
        if (request.maxFileSize() != null && request.maxFileSize() <= 0) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "maxFileSize must be positive");
        }
        if (request.maxFileCount() != null && request.maxFileCount() <= 0) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "maxFileCount must be positive");
        }
        if (request.status() != null && !ALLOWED_STATUS.contains(request.status())) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "invalid material status");
        }
        validateJsonObject(request.formSchema(), "formSchema");
        validateJsonObject(request.validationRules(), "validationRules");
    }

    private void validateJsonObject(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            return;
        }
        try {
            JsonNode node = objectMapper.readTree(value);
            if (!node.isObject()) {
                throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                        fieldName + " must be a JSON object");
            }
        } catch (AppException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    fieldName + " must be valid JSON");
        }
    }

    private String normalizeCode(String materialCode) {
        return materialCode.trim().toUpperCase(Locale.ROOT);
    }

    private MaterialTypeConfigDto mapRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new MaterialTypeConfigDto(
                rs.getLong("id"),
                rs.getString("material_code"),
                rs.getString("material_name"),
                rs.getString("description"),
                rs.getString("applicable_intern_types"),
                rs.getString("submitter_role"),
                rs.getBoolean("required"),
                rs.getBoolean("require_college_review"),
                rs.getBoolean("require_paper_check"),
                rs.getString("allowed_extensions"),
                rs.getLong("max_file_size"),
                rs.getInt("max_file_count"),
                rs.getString("form_schema"),
                rs.getString("validation_rules"),
                rs.getString("template_path"),
                rs.getTimestamp("deadline_at") == null
                        ? null
                        : rs.getTimestamp("deadline_at").toLocalDateTime(),
                rs.getInt("sort_order"),
                rs.getString("status")
        );
    }
}
