package cn.wfit.internship.security;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class UserAccessIntegrationTest {

    private static final String PASSWORD = "Password123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void seedUsers() {
        cleanup();
        Long studentRole = ensureRole("STUDENT", "实习生");
        Long schoolRole = ensureRole("SCHOOL_ADMIN", "学校管理员");
        Long collegeRole = ensureRole("COLLEGE_ADMIN", "学院管理员");
        ensurePermission(schoolRole, "user:read", "查看用户", "user", "read");
        ensurePermission(collegeRole, "user:read", "查看用户", "user", "read");

        insertDept(980L, "USER_COLLEGE_A", "用户学院A");
        insertDept(981L, "USER_COLLEGE_B", "用户学院B");
        insertUser(9801L, "scope-student", "越权学生", 980L, studentRole);
        insertUser(9802L, "scope-admin", "学校管理员", null, schoolRole);
        insertUser(9803L, "scope-college", "学院管理员", 980L, collegeRole);
        insertUser(9804L, "scope-other-user", "其他学院用户", 981L, studentRole);
    }

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN (9801, 9802, 9803, 9804)");
        jdbcTemplate.update("DELETE FROM sys_operation_log WHERE actor_id IN (9801, 9802, 9803, 9804)");
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (9801, 9802, 9803, 9804)");
        jdbcTemplate.update("DELETE FROM sys_role_permission WHERE permission_id IN (SELECT id FROM sys_permission WHERE permission_code = 'user:read')");
        jdbcTemplate.update("DELETE FROM sys_permission WHERE permission_code = 'user:read'");
        jdbcTemplate.update("DELETE FROM sys_dept WHERE id IN (980, 981)");
        jdbcTemplate.update("DELETE FROM sys_role WHERE role_code IN ('STUDENT', 'SCHOOL_ADMIN', 'COLLEGE_ADMIN') AND NOT EXISTS (SELECT 1 FROM sys_user_role WHERE sys_user_role.role_id = sys_role.id)");
    }

    @Test
    void userReadRequiresPermissionAndDataScope() throws Exception {
        String studentToken = login("scope-student");
        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300));

        String adminToken = login("scope-admin");
        MvcResult adminResult = mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        JsonNode adminBody = objectMapper.readTree(adminResult.getResponse().getContentAsString());
        org.junit.jupiter.api.Assertions.assertTrue(
                adminBody.path("data").path("total").asLong() >= 4);

        String collegeToken = login("scope-college");
        MvcResult collegeResult = mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + collegeToken))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode collegeBody = objectMapper.readTree(collegeResult.getResponse().getContentAsString());
        org.junit.jupiter.api.Assertions.assertEquals(2, collegeBody.path("data").path("total").asInt());
        collegeBody.path("data").path("items").forEach(item ->
                org.junit.jupiter.api.Assertions.assertEquals(980L, item.path("deptId").asLong()));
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

    private void ensurePermission(Long roleId, String code, String name, String resource, String action) {
        var existing = jdbcTemplate.queryForList(
                "SELECT id FROM sys_permission WHERE permission_code = ? AND is_deleted = 0",
                Long.class, code);
        Long permissionId;
        if (existing.isEmpty()) {
            jdbcTemplate.update(
                    """
                    INSERT INTO sys_permission (permission_code, permission_name, resource, action, status,
                                                create_time, update_time, is_deleted, version)
                    VALUES (?, ?, ?, ?, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                    """, code, name, resource, action);
            permissionId = jdbcTemplate.queryForObject(
                    "SELECT id FROM sys_permission WHERE permission_code = ? AND is_deleted = 0",
                    Long.class, code);
        } else {
            permissionId = existing.get(0);
        }
        var links = jdbcTemplate.queryForList(
                "SELECT id FROM sys_role_permission WHERE role_id = ? AND permission_id = ? AND is_deleted = 0",
                Long.class, roleId, permissionId);
        if (links.isEmpty()) {
            jdbcTemplate.update(
                    """
                    INSERT INTO sys_role_permission (role_id, permission_id, create_time, update_time, is_deleted, version)
                    VALUES (?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                    """, roleId, permissionId);
        }
    }
}
