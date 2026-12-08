package cn.wfit.internship.material;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuditWorkflowIntegrationTest {

    private static final String PASSWORD = "Password123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void seedAuditData() {
        cleanup();
        insertDept(960L, "AUDIT_COLLEGE", "审核学院");
        Long studentRole = ensureRole("STUDENT", "实习生");
        Long teacherRole = ensureRole("TEACHER", "指导教师");
        Long collegeRole = ensureRole("COLLEGE_ADMIN", "学院管理员");
        ensurePermission(teacherRole, "material:audit", "审核材料", "material", "audit");
        ensurePermission(collegeRole, "material:college-audit", "学院复核", "material", "college-audit");
        insertUser(9601L, "audit-student", "审核学生", 960L, studentRole);
        insertUser(9602L, "audit-teacher", "审核教师", 960L, teacherRole);
        insertUser(9603L, "audit-college", "审核学院管理员", 960L, collegeRole);
        insertBatch(9600L, "AUDIT-BATCH");
        jdbcTemplate.update(
                """
                INSERT INTO intern_teacher_student
                    (teacher_id, student_id, batch_id, assigned_at, create_time, update_time, is_deleted, version)
                VALUES (9602, 9601, 9600, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """
        );
    }

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("DELETE FROM sys_notice WHERE receiver_id IN (9601, 9602, 9603)");
        jdbcTemplate.update("DELETE FROM material_audit_log WHERE submission_id IN (SELECT id FROM material_submission WHERE student_id = 9601)");
        jdbcTemplate.update("DELETE FROM material_version WHERE submission_id IN (SELECT id FROM material_submission WHERE student_id = 9601)");
        jdbcTemplate.update("DELETE FROM material_submission WHERE student_id = 9601");
        jdbcTemplate.update("DELETE FROM material_file WHERE uploader_id IN (9601, 9602, 9603)");
        jdbcTemplate.update("DELETE FROM intern_teacher_student WHERE teacher_id = 9602");
        jdbcTemplate.update("DELETE FROM intern_batch WHERE id = 9600");
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN (9601, 9602, 9603)");
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (9601, 9602, 9603)");
        jdbcTemplate.update("DELETE FROM sys_role_permission WHERE permission_id IN (SELECT id FROM sys_permission WHERE permission_code IN ('material:audit', 'material:college-audit'))");
        jdbcTemplate.update("DELETE FROM sys_permission WHERE permission_code IN ('material:audit', 'material:college-audit')");
        jdbcTemplate.update("DELETE FROM sys_dept WHERE id = 960");
        jdbcTemplate.update("DELETE FROM sys_role WHERE role_code IN ('STUDENT', 'TEACHER', 'COLLEGE_ADMIN') AND NOT EXISTS (SELECT 1 FROM sys_user_role WHERE sys_user_role.role_id = sys_role.id)");
    }

    @Test
    void returnRequiresReasonAndApproveChecksVersion() throws Exception {
        long submissionId = createAndSubmit("audit-student");

        String teacherToken = login("audit-teacher");
        mockMvc.perform(get("/api/v1/audits")
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.items.length()").value(1));

        mockMvc.perform(post("/api/v1/audits/" + submissionId + "/return")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"expectedVersion":1,"reason":"  "}
                                 """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value(42200));

        mockMvc.perform(post("/api/v1/audits/" + submissionId + "/return")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"expectedVersion":1,"reason":"请补充单位盖章"}
                                 """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("RETURNED_BY_TEACHER"));

        Integer studentNoticeCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_notice WHERE receiver_id = 9601 AND business_id = ?",
                Integer.class,
                submissionId
        );
        org.junit.jupiter.api.Assertions.assertEquals(1, studentNoticeCount);

        String studentToken = login("audit-student");
        mockMvc.perform(put("/api/v1/submissions/" + submissionId + "/draft")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"contentJson":"{\\"text\\":\\"补正后版本\\"}","attachmentFileIds":[]}
                                 """))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/submissions/" + submissionId + "/submit")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"contentJson":"{\\"text\\":\\"补正后版本\\"}","attachmentFileIds":[]}
                                 """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentVersionNo").value(2));

        mockMvc.perform(post("/api/v1/audits/" + submissionId + "/approve")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"expectedVersion":1,"reason":null}
                                 """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40900));

        mockMvc.perform(post("/api/v1/audits/" + submissionId + "/approve")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"expectedVersion":2,"reason":null}
                                 """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_COLLEGE"));

        String collegeToken = login("audit-college");
        mockMvc.perform(post("/api/v1/audits/" + submissionId + "/approve")
                        .header("Authorization", "Bearer " + collegeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"expectedVersion":2,"reason":null}
                                 """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_PAPER_CHECK"));

        Integer approveLogs = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM material_audit_log
                WHERE submission_id = ? AND action = 'APPROVE'
                  AND from_status IN ('PENDING_TEACHER', 'PENDING_COLLEGE')
                """,
                Integer.class,
                submissionId
        );
        Integer returnLogs = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM material_audit_log
                WHERE submission_id = ? AND action = 'RETURN'
                  AND comment_text = '请补充单位盖章'
                """,
                Integer.class,
                submissionId
        );
        org.junit.jupiter.api.Assertions.assertEquals(2, approveLogs);
        org.junit.jupiter.api.Assertions.assertEquals(1, returnLogs);
    }

    private long createAndSubmit(String username) throws Exception {
        String token = login(username);
        long materialTypeId = jdbcTemplate.queryForObject(
                "SELECT id FROM material_type_config WHERE material_code = 'INTERNSHIP_MANUAL' AND is_deleted = 0",
                Long.class
        );
        MvcResult created = mockMvc.perform(post("/api/v1/submissions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {
                                   "batchId":9600,
                                   "materialTypeId":%d,
                                   "contentJson":"{\\"text\\":\\"初版\\"}",
                                   "attachmentFileIds":[]
                                 }
                                 """.formatted(materialTypeId)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = objectMapper.readTree(created.getResponse().getContentAsString());
        long submissionId = body.path("data").path("id").asLong();
        mockMvc.perform(post("/api/v1/submissions/" + submissionId + "/submit")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"contentJson":"{\\"text\\":\\"初版\\"}","attachmentFileIds":[]}
                                 """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_TEACHER"));
        return submissionId;
    }

    private String login(String username) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"username":"%s","password":"Password123!"}
                                 """.formatted(username)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.path("data").path("accessToken").asText();
    }

    private void insertDept(long id, String code, String name) {
        jdbcTemplate.update(
                """
                INSERT INTO sys_dept (id, parent_id, dept_code, dept_name, dept_type, sort_order, status,
                                      create_time, update_time, is_deleted, version)
                VALUES (?, NULL, ?, ?, 'COLLEGE', 0, 'ACTIVE',
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                id, code, name
        );
    }

    private void insertBatch(long id, String code) {
        jdbcTemplate.update(
                """
                INSERT INTO intern_batch
                    (id, batch_code, batch_name, academic_year, semester, open_at, close_at,
                     allow_late_submission, status, rule_config, dept_id,
                     create_time, update_time, is_deleted, version)
                VALUES (?, ?, '审核测试批次', '2026', '春季',
                        DATEADD('DAY', -1, CURRENT_TIMESTAMP), DATEADD('DAY', 30, CURRENT_TIMESTAMP),
                        FALSE, 'OPEN', '{}', NULL,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                id, code
        );
    }

    private void insertUser(long id, String username, String realName, Long deptId, Long roleId) {
        jdbcTemplate.update(
                """
                INSERT INTO sys_user (id, username, password, real_name, dept_id, status,
                                      failed_login_attempts, locked_until,
                                      create_time, update_time, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, 'ACTIVE', 0, NULL,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                id, username, new BCryptPasswordEncoder().encode(PASSWORD), realName, deptId
        );
        jdbcTemplate.update(
                """
                INSERT INTO sys_user_role (user_id, role_id, create_time, update_time, is_deleted, version)
                VALUES (?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                id, roleId
        );
    }

    private Long ensureRole(String roleCode, String roleName) {
        var existingIds = jdbcTemplate.queryForList(
                "SELECT id FROM sys_role WHERE role_code = ? AND is_deleted = 0",
                Long.class,
                roleCode
        );
        if (!existingIds.isEmpty()) {
            return existingIds.get(0);
        }
        jdbcTemplate.update(
                """
                INSERT INTO sys_role (role_code, role_name, data_scope, status, create_time, update_time, is_deleted, version)
                VALUES (?, ?, 'SELF', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                roleCode, roleName
        );
        return jdbcTemplate.queryForObject(
                "SELECT id FROM sys_role WHERE role_code = ? AND is_deleted = 0",
                Long.class,
                roleCode
        );
    }

    private void ensurePermission(Long roleId, String code, String name, String resource, String action) {
        var existing = jdbcTemplate.queryForList(
                "SELECT id FROM sys_permission WHERE permission_code = ? AND is_deleted = 0",
                Long.class,
                code
        );
        Long permissionId;
        if (existing.isEmpty()) {
            jdbcTemplate.update(
                    """
                    INSERT INTO sys_permission (permission_code, permission_name, resource, action, status,
                                                create_time, update_time, is_deleted, version)
                    VALUES (?, ?, ?, ?, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                    """,
                    code, name, resource, action
            );
            permissionId = jdbcTemplate.queryForObject(
                    "SELECT id FROM sys_permission WHERE permission_code = ? AND is_deleted = 0",
                    Long.class,
                    code
            );
        } else {
            permissionId = existing.get(0);
        }
        var links = jdbcTemplate.queryForList(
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
                    roleId, permissionId
            );
        }
    }
}
