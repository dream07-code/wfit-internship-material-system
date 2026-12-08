package cn.wfit.internship.security;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.material.MaterialTypeService;
import cn.wfit.internship.material.SubmissionService;
import cn.wfit.internship.material.dto.MaterialTypeConfigDto;
import cn.wfit.internship.material.dto.SubmissionCreateRequest;
import cn.wfit.internship.material.dto.SubmissionResponse;
import cn.wfit.internship.material.dto.SubmissionUpdateRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
class MaterialRuleEnforcementIntegrationTest {

    @Autowired
    private SubmissionService submissionService;

    @Autowired
    private MaterialTypeService materialTypeService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private CurrentUser student;
    private CurrentUser teacher;

    @BeforeEach
    void seedRules() {
        cleanup();
        Long studentRole = ensureRole("STUDENT", "实习生");
        Long teacherRole = ensureRole("TEACHER", "指导教师");
        insertDept(9870L, "RULE_COLLEGE", "规则学院");
        insertUser(9871L, "rule-student", "规则学生", 9870L, studentRole);
        insertUser(9872L, "rule-teacher", "规则教师", 9870L, teacherRole);
        insertBatch(9871L, "RULE-OPEN-BATCH", LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(30));
        insertBatch(9872L, "RULE-CLOSED-BATCH", LocalDateTime.now().minusDays(30), LocalDateTime.now().minusDays(1));

        student = new CurrentUser(9871L, "rule-student", "STUDENT", 9870L, null, Set.of());
        teacher = new CurrentUser(9872L, "rule-teacher", "TEACHER", 9870L, null, Set.of());
    }

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("DELETE FROM material_audit_log WHERE submission_id IN (SELECT id FROM material_submission WHERE student_id IN (9871, 9872))");
        jdbcTemplate.update("DELETE FROM material_version WHERE submission_id IN (SELECT id FROM material_submission WHERE student_id IN (9871, 9872))");
        jdbcTemplate.update("DELETE FROM material_submission WHERE student_id IN (9871, 9872)");
        jdbcTemplate.update("DELETE FROM material_file WHERE uploader_id IN (9871, 9872)");
        jdbcTemplate.update("DELETE FROM material_type_config WHERE material_code LIKE 'TEST_%'");
        jdbcTemplate.update("DELETE FROM intern_batch WHERE id IN (9871, 9872)");
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN (9871, 9872)");
        jdbcTemplate.update("DELETE FROM sys_operation_log WHERE actor_id IN (9871, 9872)");
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (9871, 9872)");
        jdbcTemplate.update("DELETE FROM sys_dept WHERE id = 9870");
        jdbcTemplate.update("DELETE FROM sys_role WHERE role_code IN ('STUDENT', 'TEACHER') AND NOT EXISTS (SELECT 1 FROM sys_user_role WHERE sys_user_role.role_id = sys_role.id)");
    }

    @Test
    void submitterRoleAndDeadlineAreEnforced() {
        long patrolTypeId = jdbcTemplate.queryForObject(
                "SELECT id FROM material_type_config WHERE material_code = 'PATROL_FORM' AND is_deleted = 0",
                Long.class
        );
        AppException studentFailure = assertThrows(AppException.class, () ->
                submissionService.createDraft(
                        new SubmissionCreateRequest(9871L, patrolTypeId, "{}", List.of()),
                        student
                ));
        assertEquals(42200, studentFailure.getCode());

        submissionService.createDraft(
                new SubmissionCreateRequest(9871L, patrolTypeId, "{\"note\":\"巡视正常\"}", List.of()),
                teacher
        );

        long manualTypeId = jdbcTemplate.queryForObject(
                "SELECT id FROM material_type_config WHERE material_code = 'INTERNSHIP_MANUAL' AND is_deleted = 0",
                Long.class
        );
        AppException closedBatchFailure = assertThrows(AppException.class, () ->
                submissionService.createDraft(
                        new SubmissionCreateRequest(9872L, manualTypeId, "{}", List.of()),
                        student
                ));
        assertEquals(42200, closedBatchFailure.getCode());
    }

    @Test
    void fileCountExtensionAndFormRulesAreEnforced() {
        MaterialTypeConfigDto strictFileConfig = materialTypeService.create(new MaterialTypeConfigDto(
                null, "TEST_STRICT_FILES", "严格附件材料", null, "ALL", "STUDENT",
                true, false, false, ".pdf", 10485760L, 1,
                "{\"fields\":[]}", "{}", null, null, 200, "ACTIVE"
        ));
        long fileId = insertFile(9871, "rule.png", "png", "image/png");
        AppException extensionFailure = assertThrows(AppException.class, () ->
                submissionService.createDraft(
                        new SubmissionCreateRequest(9871L, strictFileConfig.id(), "{}", List.of(fileId)),
                        student
                ));
        assertEquals(42200, extensionFailure.getCode());

        long firstPdf = insertFile(9871, "rule-one.pdf", "pdf", "application/pdf");
        long secondPdf = insertFile(9871, "rule-two.pdf", "pdf", "application/pdf");
        AppException countFailure = assertThrows(AppException.class, () ->
                submissionService.createDraft(
                        new SubmissionCreateRequest(9871L, strictFileConfig.id(), "{}", List.of(firstPdf, secondPdf)),
                        student
                ));
        assertEquals(42200, countFailure.getCode());

        MaterialTypeConfigDto requiredFieldConfig = materialTypeService.create(new MaterialTypeConfigDto(
                null, "TEST_REQUIRED_FIELD", "必填字段材料", null, "ALL", "STUDENT",
                true, false, false, ".pdf", 10485760L, 1,
                "{\"fields\":[\"title\"]}", "{\"requiredFields\":[\"title\"]}", null, null, 210, "ACTIVE"
        ));
        SubmissionResponse created = submissionService.createDraft(
                new SubmissionCreateRequest(9871L, requiredFieldConfig.id(), "{\"body\":\"missing title\"}", List.of()),
                student
        );
        AppException ruleFailure = assertThrows(AppException.class, () ->
                submissionService.submit(created.id(),
                        new SubmissionUpdateRequest("{\"body\":\"missing title\"}", List.of()), student)
        );
        assertEquals(42200, ruleFailure.getCode());

        submissionService.updateDraft(created.id(),
                new SubmissionUpdateRequest("{\"title\":\"有标题\",\"body\":\"ok\"}", List.of()), student);
        submissionService.submit(created.id(),
                new SubmissionUpdateRequest("{\"title\":\"有标题\",\"body\":\"ok\"}", List.of()), student);
    }

    private long insertFile(long uploaderId, String originalName, String extension, String mime) {
        String storedName = java.util.UUID.randomUUID() + "." + extension;
        jdbcTemplate.update(
                """
                INSERT INTO material_file
                    (original_name, stored_name, mime_type, extension, size_bytes, sha256,
                     storage_path, uploader_id, create_time, update_time, is_deleted, version)
                VALUES (?, ?, ?, ?, 10, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                originalName, storedName, mime, extension,
                java.util.UUID.randomUUID().toString().replace("-", ""),
                "target/test-files/rule/" + storedName,
                uploaderId
        );
        return jdbcTemplate.queryForObject(
                "SELECT id FROM material_file WHERE stored_name = ?",
                Long.class, storedName);
    }

    private void insertBatch(long id, String code, LocalDateTime openAt, LocalDateTime closeAt) {
        jdbcTemplate.update(
                """
                INSERT INTO intern_batch
                    (id, batch_code, batch_name, academic_year, semester, open_at, close_at,
                     allow_late_submission, status, rule_config, dept_id,
                     create_time, update_time, is_deleted, version)
                VALUES (?, ?, '规则测试批次', '2026', '春季', ?, ?,
                        FALSE, 'OPEN', '{}', NULL,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """, id, code, openAt, closeAt);
    }

    private void insertDept(long id, String code, String name) {
        jdbcTemplate.update(
                """
                INSERT INTO sys_dept (id, parent_id, dept_code, dept_name, dept_type, sort_order, status,
                                      create_time, update_time, is_deleted, version)
                VALUES (?, NULL, ?, ?, 'COLLEGE', 0, 'ACTIVE',
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """, id, code, name);
    }

    private void insertUser(long id, String username, String realName, Long deptId, Long roleId) {
        jdbcTemplate.update(
                """
                INSERT INTO sys_user (id, username, password, real_name, dept_id, status,
                                      failed_login_attempts, locked_until,
                                      create_time, update_time, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, 'ACTIVE', 0, NULL,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """, id, username,
                new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("Password123!"),
                realName, deptId);
        jdbcTemplate.update(
                """
                INSERT INTO sys_user_role (user_id, role_id, create_time, update_time, is_deleted, version)
                VALUES (?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """, id, roleId);
    }

    private Long ensureRole(String roleCode, String roleName) {
        var ids = jdbcTemplate.queryForList(
                "SELECT id FROM sys_role WHERE role_code = ? AND is_deleted = 0",
                Long.class, roleCode);
        if (!ids.isEmpty()) return ids.get(0);
        jdbcTemplate.update(
                """
                INSERT INTO sys_role (role_code, role_name, data_scope, status, create_time, update_time, is_deleted, version)
                VALUES (?, ?, 'SELF', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """, roleCode, roleName);
        return jdbcTemplate.queryForObject(
                "SELECT id FROM sys_role WHERE role_code = ? AND is_deleted = 0",
                Long.class, roleCode);
    }
}
