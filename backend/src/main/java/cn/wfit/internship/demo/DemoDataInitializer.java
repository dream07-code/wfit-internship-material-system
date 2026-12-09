package cn.wfit.internship.demo;

import cn.wfit.internship.material.MaterialTypeService;
import cn.wfit.internship.material.dto.MaterialTypeConfigDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@Profile("demo")
public class DemoDataInitializer {

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;
    private final MaterialTypeService materialTypeService;
    private final String demoPassword;

    public DemoDataInitializer(
            JdbcTemplate jdbcTemplate,
            PasswordEncoder passwordEncoder,
            ObjectMapper objectMapper,
            MaterialTypeService materialTypeService,
            @Value("${app.demo.password}") String demoPassword
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        this.objectMapper = objectMapper;
        this.materialTypeService = materialTypeService;
        this.demoPassword = demoPassword;
    }

    @PostConstruct
    void seed() {
        Long studentRole = ensureRole("STUDENT", "实习生");
        Long teacherRole = ensureRole("TEACHER", "指导教师");
        Long collegeRole = ensureRole("COLLEGE_ADMIN", "学院管理员");
        Long schoolRole = ensureRole("SCHOOL_ADMIN", "学校管理员");

        ensurePermission(schoolRole, "user:read", "查看用户", "user", "read");
        ensurePermission(schoolRole, "user:create", "创建用户", "user", "create");
        ensurePermission(collegeRole, "user:read", "查看用户", "user", "read");
        ensurePermission(schoolRole, "batch:manage", "管理批次", "batch", "manage");
        ensurePermission(schoolRole, "material-type:manage", "管理材料配置", "material-type", "manage");
        ensurePermission(teacherRole, "material:audit", "审核材料", "material", "audit");
        ensurePermission(collegeRole, "material:college-audit", "学院复核", "material", "college-audit");
        ensurePermission(teacherRole, "score:input", "录入成绩", "score", "input");
        ensurePermission(collegeRole, "score:college-review", "学院复核成绩", "score", "college-review");
        ensurePermission(schoolRole, "score:school-review", "学校复核成绩", "score", "school-review");
        ensurePermission(schoolRole, "score:publish", "发布成绩", "score", "publish");
        ensurePermission(teacherRole, "award:apply", "申报评优", "award", "apply");
        ensurePermission(collegeRole, "award:college-review", "学院评优复核", "award", "college-review");
        ensurePermission(schoolRole, "award:school-review", "学校评优复核", "award", "school-review");
        ensurePermission(schoolRole, "award:manage", "管理评优规则", "award", "manage");
        ensurePermission(schoolRole, "award:publicity", "发布评优公示", "award", "publicity");
        ensurePermission(collegeRole, "report:view", "查看报表", "report", "view");
        ensurePermission(schoolRole, "report:view", "查看报表", "report", "view");
        ensurePermission(schoolRole, "report:export", "导出报表", "report", "export");

        Long deptId = ensureDept("DEMO_COLLEGE", "演示学院");
        Long studentId = ensureUser("student01", "演示学生", "S20260001", deptId, studentRole);
        Long teacherId = ensureUser("teacher01", "演示教师", "T20260001", deptId, teacherRole);
        ensureUser("college01", "演示学院管理员", null, deptId, collegeRole);
        ensureUser("admin01", "演示学校管理员", null, null, schoolRole);

        Long batchId = ensureBatch();
        ensureTeacherStudent(teacherId, studentId, batchId);
        ensureDemoSubmission(studentId, teacherId, batchId);
    }

    private Long ensureRole(String roleCode, String roleName) {
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT id FROM sys_role WHERE role_code = ? AND is_deleted = 0",
                Long.class,
                roleCode
        );
        if (!ids.isEmpty()) {
            return ids.get(0);
        }
        jdbcTemplate.update(
                """
                INSERT INTO sys_role (role_code, role_name, data_scope, status,
                                      create_time, update_time, is_deleted, version)
                VALUES (?, ?, 'SELF', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                roleCode,
                roleName
        );
        return jdbcTemplate.queryForObject(
                "SELECT id FROM sys_role WHERE role_code = ? AND is_deleted = 0",
                Long.class,
                roleCode
        );
    }

    private void ensurePermission(Long roleId, String code, String name, String resource, String action) {
        List<Long> permissionIds = jdbcTemplate.queryForList(
                "SELECT id FROM sys_permission WHERE permission_code = ? AND is_deleted = 0",
                Long.class,
                code
        );
        Long permissionId;
        if (permissionIds.isEmpty()) {
            jdbcTemplate.update(
                    """
                    INSERT INTO sys_permission (permission_code, permission_name, resource, action, status,
                                                create_time, update_time, is_deleted, version)
                    VALUES (?, ?, ?, ?, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                    """,
                    code,
                    name,
                    resource,
                    action
            );
            permissionId = jdbcTemplate.queryForObject(
                    "SELECT id FROM sys_permission WHERE permission_code = ? AND is_deleted = 0",
                    Long.class,
                    code
            );
        } else {
            permissionId = permissionIds.get(0);
        }

        List<Long> links = jdbcTemplate.queryForList(
                "SELECT id FROM sys_role_permission WHERE role_id = ? AND permission_id = ? AND is_deleted = 0",
                Long.class,
                roleId,
                permissionId
        );
        if (links.isEmpty()) {
            jdbcTemplate.update(
                    """
                    INSERT INTO sys_role_permission (role_id, permission_id, create_time, update_time, is_deleted, version)
                    VALUES (?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                    """,
                    roleId,
                    permissionId
            );
        }
    }

    private Long ensureDept(String deptCode, String deptName) {
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT id FROM sys_dept WHERE dept_code = ? AND is_deleted = 0",
                Long.class,
                deptCode
        );
        if (!ids.isEmpty()) {
            return ids.get(0);
        }
        jdbcTemplate.update(
                """
                INSERT INTO sys_dept (parent_id, dept_code, dept_name, dept_type, sort_order, status,
                                      create_time, update_time, is_deleted, version)
                VALUES (NULL, ?, ?, 'COLLEGE', 0, 'ACTIVE',
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                deptCode,
                deptName
        );
        return jdbcTemplate.queryForObject(
                "SELECT id FROM sys_dept WHERE dept_code = ? AND is_deleted = 0",
                Long.class,
                deptCode
        );
    }

    private Long ensureUser(String username, String realName, String studentNo,
                            Long deptId, Long roleId) {
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT id FROM sys_user WHERE username = ? AND is_deleted = 0",
                Long.class,
                username
        );
        Long userId;
        String passwordHash = passwordEncoder.encode(demoPassword);
        if (ids.isEmpty()) {
            jdbcTemplate.update(
                    """
                    INSERT INTO sys_user (username, password, real_name, student_no, dept_id, status,
                                          failed_login_attempts, locked_until,
                                          create_time, update_time, is_deleted, version)
                    VALUES (?, ?, ?, ?, ?, 'ACTIVE', 0, NULL,
                            CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                    """,
                    username,
                    passwordHash,
                    realName,
                    studentNo,
                    deptId
            );
            userId = jdbcTemplate.queryForObject(
                    "SELECT id FROM sys_user WHERE username = ? AND is_deleted = 0",
                    Long.class,
                    username
            );
        } else {
            userId = ids.get(0);
            jdbcTemplate.update(
                    """
                    UPDATE sys_user
                    SET password = ?, real_name = ?, student_no = COALESCE(?, student_no),
                        dept_id = COALESCE(?, dept_id), status = 'ACTIVE',
                        failed_login_attempts = 0, locked_until = NULL,
                        update_time = CURRENT_TIMESTAMP
                    WHERE id = ? AND is_deleted = 0
                    """,
                    passwordHash,
                    realName,
                    studentNo,
                    deptId,
                    userId
            );
        }

        List<Long> roleLinks = jdbcTemplate.queryForList(
                "SELECT id FROM sys_user_role WHERE user_id = ? AND role_id = ? AND is_deleted = 0",
                Long.class,
                userId,
                roleId
        );
        if (roleLinks.isEmpty()) {
            jdbcTemplate.update(
                    """
                    INSERT INTO sys_user_role (user_id, role_id, create_time, update_time, is_deleted, version)
                    VALUES (?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                    """,
                    userId,
                    roleId
            );
        }
        return userId;
    }

    private Long ensureBatch() {
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT id FROM intern_batch WHERE batch_code = 'DEMO-BATCH' AND is_deleted = 0",
                Long.class
        );
        if (!ids.isEmpty()) {
            return ids.get(0);
        }
        jdbcTemplate.update(
                """
                INSERT INTO intern_batch
                    (batch_code, batch_name, academic_year, semester, open_at, close_at,
                     allow_late_submission, status, rule_config, dept_id,
                     create_time, update_time, is_deleted, version)
                VALUES ('DEMO-BATCH', '2026届毕业生实习演示批次', '2026', '春季',
                        '2026-01-01 00:00:00', '2026-12-31 23:59:59',
                        TRUE, 'OPEN', '{}', NULL,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """
        );
        return jdbcTemplate.queryForObject(
                "SELECT id FROM intern_batch WHERE batch_code = 'DEMO-BATCH' AND is_deleted = 0",
                Long.class
        );
    }

    private void ensureTeacherStudent(Long teacherId, Long studentId, Long batchId) {
        List<Long> links = jdbcTemplate.queryForList(
                """
                SELECT id FROM intern_teacher_student
                WHERE teacher_id = ? AND student_id = ? AND batch_id = ? AND is_deleted = 0
                """,
                Long.class,
                teacherId,
                studentId,
                batchId
        );
        if (links.isEmpty()) {
            jdbcTemplate.update(
                    """
                    INSERT INTO intern_teacher_student
                        (teacher_id, student_id, batch_id, assigned_at, create_time, update_time, is_deleted, version)
                    VALUES (?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                    """,
                    teacherId,
                    studentId,
                    batchId
            );
        }
    }

    private void ensureDemoSubmission(Long studentId, Long teacherId, Long batchId) {
        List<Long> existing = jdbcTemplate.queryForList(
                """
                SELECT id FROM material_submission
                WHERE student_id = ? AND batch_id = ? AND material_type_id = (
                    SELECT id FROM material_type_config WHERE material_code = 'INTERNSHIP_MANUAL' AND is_deleted = 0
                ) AND is_deleted = 0
                """,
                Long.class,
                studentId,
                batchId
        );
        if (!existing.isEmpty()) {
            return;
        }

        MaterialTypeConfigDto materialType = materialTypeService.findByCode("INTERNSHIP_MANUAL");
        if (materialType == null) {
            throw new IllegalStateException("demo material type is missing");
        }
        String ruleSnapshot;
        try {
            ruleSnapshot = objectMapper.writeValueAsString(materialType);
        } catch (Exception exception) {
            throw new IllegalStateException("cannot serialize demo rule snapshot", exception);
        }

        jdbcTemplate.update(
                """
                INSERT INTO material_submission
                    (batch_id, student_id, material_type_id, content_json, current_version_no,
                     status, attachment_file_ids, rule_snapshot,
                     create_time, update_time, created_by, updated_by, is_deleted, version)
                VALUES (?, ?, ?, ?, 2, 'PENDING_TEACHER', '', ?,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, ?, ?, 0, 0)
                """,
                batchId,
                studentId,
                materialType.id(),
                """
                {"text":"演示材料：已退回后重新提交的版本"}
                """.trim(),
                ruleSnapshot,
                studentId,
                studentId
        );
        Long submissionId = jdbcTemplate.queryForObject(
                """
                SELECT id FROM material_submission
                WHERE student_id = ? AND batch_id = ? AND material_type_id = ? AND is_deleted = 0
                ORDER BY id DESC LIMIT 1
                """,
                Long.class,
                studentId,
                batchId,
                materialType.id()
        );

        jdbcTemplate.update(
                """
                INSERT INTO material_version
                    (submission_id, version_no, content_json, file_snapshot_json,
                     submitter_id, submitter_role, status, submitted_at,
                     create_time, update_time, is_deleted, version)
                VALUES (?, 1, ?, '[]', ?, 'STUDENT', 'RETURNED_BY_TEACHER',
                        CURRENT_TIMESTAMP,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                submissionId,
                """
                {"text":"演示材料：初版，等待补正"}
                """.trim(),
                studentId
        );
        jdbcTemplate.update(
                """
                INSERT INTO material_version
                    (submission_id, version_no, content_json, file_snapshot_json,
                     submitter_id, submitter_role, status, submitted_at,
                     create_time, update_time, is_deleted, version)
                VALUES (?, 2, ?, '[]', ?, 'STUDENT', 'PENDING_TEACHER',
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                submissionId,
                """
                {"text":"演示材料：已退回后重新提交的版本"}
                """.trim(),
                studentId
        );
        jdbcTemplate.update(
                """
                INSERT INTO material_audit_log
                    (submission_id, version_no, auditor_id, auditor_role, action, comment_text,
                     from_status, to_status, audited_at,
                     create_time, update_time, is_deleted, version)
                VALUES (?, 1, ?, 'TEACHER', 'RETURN', '请补充单位盖章',
                        'PENDING_TEACHER', 'RETURNED_BY_TEACHER',
                        CURRENT_TIMESTAMP,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                submissionId,
                teacherId
        );
        jdbcTemplate.update(
                """
                INSERT INTO material_audit_log
                    (submission_id, version_no, auditor_id, auditor_role, action, comment_text,
                     from_status, to_status, audited_at,
                     create_time, update_time, is_deleted, version)
                VALUES (?, 2, ?, 'STUDENT', 'SUBMIT', NULL,
                        'RETURNED_BY_TEACHER', 'PENDING_TEACHER',
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                submissionId,
                studentId
        );
        jdbcTemplate.update(
                """
                INSERT INTO sys_notice
                    (receiver_id, notice_type, title, content, business_type, business_id,
                     business_url, create_time, update_time, created_by, updated_by, is_deleted, version)
                VALUES (?, 'MATERIAL_RETURNED', '实习材料被退回', '请补充单位盖章后重新提交。',
                        'SUBMISSION', ?, CONCAT('/materials/', ?),
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, ?, ?, 0, 0)
                """,
                studentId,
                submissionId,
                submissionId,
                teacherId,
                teacherId
        );
    }
}
