package cn.wfit.internship.auth;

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
class AuthIntegrationTest {

    private static final String USERNAME = "auth-student";
    private static final String PASSWORD = "Password123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void seedUser() {
        cleanup();
        Long roleId = ensureRole("STUDENT", "实习生");
        String passwordHash = new BCryptPasswordEncoder().encode(PASSWORD);
        jdbcTemplate.update(
                """
                INSERT INTO sys_user
                    (id, username, password, real_name, student_no, dept_id, status,
                     failed_login_attempts, locked_until,
                     create_time, update_time, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, ?, 'ACTIVE', 0, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                9001L, USERNAME, passwordHash, "测试学生", "S9001", 10L
        );
        jdbcTemplate.update(
                """
                INSERT INTO sys_user_role (user_id, role_id, create_time, update_time, is_deleted, version)
                VALUES (?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                9001L, roleId
        );
    }

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id = 9001");
        jdbcTemplate.update("DELETE FROM sys_user WHERE id = 9001");
    }

    @Test
    void loginRejectsWrongPassword() throws Exception {
        for (int attempt = 1; attempt <= 5; attempt++) {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                     {"username":"auth-student","password":"WrongPassword1!"}
                                     """))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value(40100));
        }

        MvcResult lockedResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"username":"auth-student","password":"Password123!"}
                                 """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(40100))
                .andReturn();

        String body = lockedResult.getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertFalse(body.contains("$2a$"));
        org.junit.jupiter.api.Assertions.assertFalse(body.contains("accessToken"));
    }

    @Test
    void loginReturnsTokensAndSupportsCurrentUser() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"username":"auth-student","password":"Password123!"}
                                 """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.data.expiresIn").value(1800))
                .andExpect(jsonPath("$.data.user.username").value(USERNAME))
                .andReturn();

        JsonNode loginBody = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String accessToken = loginBody.path("data").path("accessToken").asText();
        org.junit.jupiter.api.Assertions.assertFalse(
                loginResult.getResponse().getContentAsString().contains("$2a$"));

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.username").value(USERNAME))
                .andExpect(jsonPath("$.data.primaryRole").value("STUDENT"));
    }

    private Long ensureRole(String roleCode, String roleName) {
        var existingIds = jdbcTemplate.queryForList(
                "SELECT id FROM sys_role WHERE role_code = ? AND is_deleted = 0",
                Long.class,
                roleCode
        );
        Long existing = existingIds.isEmpty() ? null : existingIds.get(0);
        if (existing != null) {
            return existing;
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
}
