package cn.wfit.internship.material;

import cn.wfit.internship.material.dto.MaterialTypeConfigDto;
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
class MaterialTypeIntegrationTest {

    private static final String PASSWORD = "Password123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void seedAdmin() {
        cleanup();
        Long schoolRole = ensureRole("SCHOOL_ADMIN", "学校管理员");
        Long studentRole = ensureRole("STUDENT", "实习生");
        ensurePermission(schoolRole, "material-type:manage", "管理材料配置", "material-type", "manage");
        insertUser(9301L, "material-admin", "材料管理员", schoolRole);
        insertUser(9302L, "material-student", "材料学生", studentRole);
    }

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN (9301, 9302)");
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (9301, 9302)");
        jdbcTemplate.update("DELETE FROM sys_role_permission WHERE permission_id IN (SELECT id FROM sys_permission WHERE permission_code = 'material-type:manage')");
        jdbcTemplate.update("DELETE FROM sys_permission WHERE permission_code = 'material-type:manage'");
        jdbcTemplate.update("DELETE FROM sys_role WHERE role_code IN ('SCHOOL_ADMIN', 'STUDENT') AND NOT EXISTS (SELECT 1 FROM sys_user_role WHERE sys_user_role.role_id = sys_role.id)");
        jdbcTemplate.update("DELETE FROM material_type_config WHERE material_code LIKE 'TEST_%'");
    }

    @Test
    void schoolAdminCanConfigureSevenMaterialTypes() throws Exception {
        String adminToken = login("material-admin");

        mockMvc.perform(get("/api/v1/material-types")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.items.length()").value(7));

        mockMvc.perform(post("/api/v1/material-types")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(configJson("TEST_DUPLICATE", "重复材料", "{}", "{}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(post("/api/v1/material-types")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(configJson("TEST_DUPLICATE", "重复材料", "{}", "{}")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(40900));

        mockMvc.perform(post("/api/v1/material-types")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(configJson("TEST_INVALID_JSON", "非法规则", "{invalid", "{}")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value(42200));

        String studentToken = login("material-student");
        mockMvc.perform(post("/api/v1/material-types")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(configJson("TEST_STUDENT", "学生材料", "{}", "{}")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300));
    }

    private String configJson(String code, String name, String formSchema, String validationRules) throws Exception {
        return """
               {
                 "materialCode":"%s",
                 "materialName":"%s",
                 "applicableInternTypes":"ALL",
                 "submitterRole":"STUDENT",
                 "required":true,
                 "requireCollegeReview":true,
                 "requirePaperCheck":true,
                 "allowedExtensions":".pdf,.docx",
                 "maxFileSize":10485760,
                 "maxFileCount":1,
                 "formSchema":%s,
                 "validationRules":%s,
                 "sortOrder":99,
                 "status":"ACTIVE"
               }
               """.formatted(code, name, objectMapper.writeValueAsString(formSchema), objectMapper.writeValueAsString(validationRules));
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

    private void insertUser(long id, String username, String realName, Long roleId) {
        jdbcTemplate.update(
                """
                INSERT INTO sys_user (id, username, password, real_name, status,
                                      failed_login_attempts, locked_until,
                                      create_time, update_time, is_deleted, version)
                VALUES (?, ?, ?, ?, 'ACTIVE', 0, NULL,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                id, username, new BCryptPasswordEncoder().encode(PASSWORD), realName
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
