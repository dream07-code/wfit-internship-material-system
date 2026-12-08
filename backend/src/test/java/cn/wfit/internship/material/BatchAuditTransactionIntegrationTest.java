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

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BatchAuditTransactionIntegrationTest {

    private static final String PASSWORD = "Password123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void seedBatchAuditData() {
        cleanup();
        insertDept(970L, "BATCH_AUDIT_COLLEGE", "批量审核学院");
        Long studentRole = ensureRole("STUDENT", "实习生");
        Long teacherRole = ensureRole("TEACHER", "指导教师");
        Long collegeRole = ensureRole("COLLEGE_ADMIN", "学院管理员");
        ensurePermission(teacherRole, "material:audit", "审核材料", "material", "audit");
        ensurePermission(collegeRole, "material:college-audit", "学院复核", "material", "college-audit");
        insertUser(9701L, "batch-teacher", "批量审核教师", 970L, teacherRole);
        insertUser(9702L, "batch-student-1", "批量学生一", 970L, studentRole);
        insertUser(9703L, "batch-student-2", "批量学生二", 970L, studentRole);
        insertUser(9704L, "batch-student-3", "批量学生三", 970L, studentRole);
        insertUser(9705L, "batch-college", "批量学院管理员", 970L, collegeRole);
        insertBatch(9700L, "BATCH-AUDIT");
        assignTeacher(9702L);
        assignTeacher(9703L);
    }

    @AfterEach
    void cleanup() {
        List<Long> submissionIds = jdbcTemplate.queryForList(
                "SELECT id FROM material_submission WHERE student_id IN (9702, 9703, 9704)",
                Long.class
        );
        for (Long submissionId : submissionIds) {
            jdbcTemplate.update("DELETE FROM sys_notice WHERE business_id = ?", submissionId);
            jdbcTemplate.update("DELETE FROM material_audit_log WHERE submission_id = ?", submissionId);
            jdbcTemplate.update("DELETE FROM material_version WHERE submission_id = ?", submissionId);
        }
        jdbcTemplate.update("DELETE FROM material_submission WHERE student_id IN (9702, 9703, 9704)");
        jdbcTemplate.update("DELETE FROM material_file WHERE uploader_id IN (9701, 9702, 9703, 9704, 9705)");
        jdbcTemplate.update("DELETE FROM intern_teacher_student WHERE teacher_id = 9701");
        jdbcTemplate.update("DELETE FROM intern_batch WHERE id = 9700");
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN (9701, 9702, 9703, 9704, 9705)");
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (9701, 9702, 9703, 9704, 9705)");
        jdbcTemplate.update("DELETE FROM sys_role_permission WHERE permission_id IN (SELECT id FROM sys_permission WHERE permission_code IN ('material:audit', 'material:college-audit'))");
        jdbcTemplate.update("DELETE FROM sys_permission WHERE permission_code IN ('material:audit', 'material:college-audit')");
        jdbcTemplate.update("DELETE FROM sys_dept WHERE id = 970");
        jdbcTemplate.update("DELETE FROM sys_role WHERE role_code IN ('STUDENT', 'TEACHER', 'COLLEGE_ADMIN') AND NOT EXISTS (SELECT 1 FROM sys_user_role WHERE sys_user_role.role_id = sys_role.id)");
    }

    @Test
    void batchAuditRollsBackOnPartialFailure() throws Exception {
        long first = createAndSubmit("batch-student-1");
        long second = createAndSubmit("batch-student-2");
        long third = createAndSubmit("batch-student-3");

        String teacherToken = login("batch-teacher");
        mockMvc.perform(post("/api/v1/audits/batch-approve")
                        .header("Authorization", "Bearer " + teacherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"items":[{"submissionId":%d,"expectedVersion":1},{"submissionId":%d,"expectedVersion":1},{"submissionId":%d,"expectedVersion":1}]}
                                 """.formatted(first, second, third)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.approvedIds.length()").value(0))
                .andExpect(jsonPath("$.data.failures.length()").value(1))
                .andExpect(jsonPath("$.data.failures[0].submissionId").value(third))
                .andExpect(jsonPath("$.data.failures[0].reason").isNotEmpty());

        org.junit.jupiter.api.Assertions.assertEquals("PENDING_TEACHER", statusOf(first));
        org.junit.jupiter.api.Assertions.assertEquals("PENDING_TEACHER", statusOf(second));
        org.junit.jupiter.api.Assertions.assertEquals("PENDING_TEACHER", statusOf(third));

        Integer approveLogs = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM material_audit_log
                WHERE submission_id IN (?, ?, ?) AND action = 'APPROVE'
                """,
                Integer.class,
                first,
                second,
                third
        );
        org.junit.jupiter.api.Assertions.assertEquals(0, approveLogs);

        Integer collegeNotices = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_notice WHERE receiver_id = 9705",
                Integer.class
        );
        org.junit.jupiter.api.Assertions.assertEquals(0, collegeNotices);
    }

    private String statusOf(long submissionId) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM material_submission WHERE id = ?",
                String.class,
                submissionId
        );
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
                                   "batchId":9700,
                                   "materialTypeId":%d,
                                   "contentJson":"{\\"text\\":\\"批量版本\\"}",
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
                                 {"contentJson":"{\\"text\\":\\"批量版本\\"}","attachmentFileIds":[]}
                                 """))
                .andExpect(status().isOk());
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

    private void assignTeacher(long studentId) {
        jdbcTemplate.update(
                """
                INSERT INTO intern_teacher_student
                    (teacher_id, student_id, batch_id, assigned_at, create_time, update_time, is_deleted, version)
                VALUES (9701, ?, 9700, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                studentId
        );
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
                VALUES (?, ?, '批量审核批次', '2026', '春季',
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
