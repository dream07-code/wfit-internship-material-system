package cn.wfit.internship.auth;

import cn.wfit.internship.common.api.ApiResponse;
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
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DataScopeIntegrationTest {

    private static final String PASSWORD = "Password123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void seedScopeData() {
        cleanup();

        Long studentRole = ensureRole("STUDENT", "实习生");
        Long teacherRole = ensureRole("TEACHER", "指导教师");
        Long collegeRole = ensureRole("COLLEGE_ADMIN", "学院管理员");
        Long schoolRole = ensureRole("SCHOOL_ADMIN", "学校管理员");

        insertDept(10L, "COLLEGE_A", "学院A");
        insertDept(20L, "COLLEGE_B", "学院B");

        String passwordHash = new BCryptPasswordEncoder().encode(PASSWORD);
        insertUser(101L, "scope-student-a", "学生A", 10L, passwordHash);
        insertUser(102L, "scope-student-b", "学生B", 20L, passwordHash);
        insertUser(201L, "scope-teacher", "教师", 10L, passwordHash);
        insertUser(301L, "scope-college", "学院管理员", 10L, passwordHash);
        insertUser(401L, "scope-school", "学校管理员", null, passwordHash);

        assignRole(101L, studentRole);
        assignRole(102L, studentRole);
        assignRole(201L, teacherRole);
        assignRole(301L, collegeRole);
        assignRole(401L, schoolRole);

        jdbcTemplate.update(
                """
                INSERT INTO intern_teacher_student
                    (teacher_id, student_id, batch_id, assigned_at, create_time, update_time, is_deleted, version)
                VALUES (201, 101, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """
        );
    }

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("DELETE FROM intern_teacher_student WHERE teacher_id = 201");
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN (101, 102, 201, 301, 401)");
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (101, 102, 201, 301, 401)");
        jdbcTemplate.update("DELETE FROM sys_dept WHERE id IN (10, 20)");
    }

    @Test
    void horizontalAccessIsForbidden() throws Exception {
        String studentToken = login("scope-student-a");
        mockMvc.perform(get("/test/students/102")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300));
        mockMvc.perform(get("/test/students/101")
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        String teacherToken = login("scope-teacher");
        mockMvc.perform(get("/test/students/102")
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300));
        mockMvc.perform(get("/test/students/101")
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        String collegeToken = login("scope-college");
        mockMvc.perform(get("/test/depts/20")
                        .header("Authorization", "Bearer " + collegeToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300));
        mockMvc.perform(get("/test/depts/10")
                        .header("Authorization", "Bearer " + collegeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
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

    private void insertUser(long id, String username, String realName, Long deptId, String passwordHash) {
        jdbcTemplate.update(
                """
                INSERT INTO sys_user (id, username, real_name, dept_id, password, status,
                                      failed_login_attempts, locked_until,
                                      create_time, update_time, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, 'ACTIVE', 0, NULL,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                id, username, realName, deptId, passwordHash
        );
    }

    private void assignRole(long userId, long roleId) {
        jdbcTemplate.update(
                """
                INSERT INTO sys_user_role (user_id, role_id, create_time, update_time, is_deleted, version)
                VALUES (?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                userId, roleId
        );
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
