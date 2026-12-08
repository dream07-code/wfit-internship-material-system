package cn.wfit.internship.internship;

import cn.wfit.internship.common.exception.AppException;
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

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BatchIntegrationTest {

    private static final String PASSWORD = "Password123!";
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private BatchService batchService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void seedAdmins() {
        cleanup();
        Long schoolRole = ensureRole("SCHOOL_ADMIN", "学校管理员");
        Long collegeRole = ensureRole("COLLEGE_ADMIN", "学院管理员");
        ensurePermission(schoolRole, "batch:manage", "管理批次", "batch", "manage");
        ensurePermission(collegeRole, "batch:manage", "管理批次", "batch", "manage");
        insertDept(710L, "BATCH_COLLEGE_A", "批次学院A");
        insertDept(720L, "BATCH_COLLEGE_B", "批次学院B");
        insertUser(9201L, "batch-admin", "学校管理员", null, schoolRole);
        insertUser(9202L, "batch-college", "学院管理员", 710L, collegeRole);
    }

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN (9201, 9202)");
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (9201, 9202)");
        jdbcTemplate.update("DELETE FROM intern_batch WHERE batch_code LIKE 'BATCH-%'");
        jdbcTemplate.update("DELETE FROM sys_permission WHERE permission_code = 'batch:manage'");
        jdbcTemplate.update("DELETE FROM sys_dept WHERE id IN (710, 720)");
        jdbcTemplate.update("DELETE FROM sys_role WHERE role_code IN ('SCHOOL_ADMIN', 'COLLEGE_ADMIN') AND NOT EXISTS (SELECT 1 FROM sys_user_role WHERE sys_user_role.role_id = sys_role.id)");
    }

    @Test
    void batchRejectsInvalidWindow() throws Exception {
        String adminToken = login("batch-admin");
        LocalDateTime openAt = LocalDateTime.now().plusDays(1);
        LocalDateTime closeAt = openAt.minusHours(1);

        mockMvc.perform(post("/api/v1/batches")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batchJson("BATCH-INVALID", "无效批次", openAt, closeAt, 710L)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value(42200));

        long closedBatchId = createClosedBatch(adminToken);
        AppException exception = assertThrows(
                AppException.class,
                () -> batchService.assertMaterialConfigAllowed(closedBatchId)
        );
        assertEquals(42200, exception.getCode());
    }

    @Test
    void collegeAdminCannotManageOtherCollegeBatch() throws Exception {
        String adminToken = login("batch-admin");
        LocalDateTime openAt = LocalDateTime.now().plusDays(1);
        LocalDateTime closeAt = openAt.plusDays(30);

        MvcResult created = mockMvc.perform(post("/api/v1/batches")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batchJson("BATCH-OTHER", "其他学院批次", openAt, closeAt, 720L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        JsonNode body = objectMapper.readTree(created.getResponse().getContentAsString());
        long batchId = body.path("data").path("id").asLong();

        String collegeToken = login("batch-college");
        mockMvc.perform(put("/api/v1/batches/" + batchId)
                        .header("Authorization", "Bearer " + collegeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"batchName":"越权修改"}
                                 """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300));
    }

    private long createClosedBatch(String adminToken) throws Exception {
        LocalDateTime openAt = LocalDateTime.now().minusDays(30);
        LocalDateTime closeAt = LocalDateTime.now().minusDays(1);
        MvcResult created = mockMvc.perform(post("/api/v1/batches")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(batchJson("BATCH-CLOSED", "已关闭批次", openAt, closeAt, 710L)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode body = objectMapper.readTree(created.getResponse().getContentAsString());
        return body.path("data").path("id").asLong();
    }

    private String batchJson(String code, String name, LocalDateTime openAt, LocalDateTime closeAt, Long deptId) {
        return """
               {
                 "batchCode":"%s",
                 "batchName":"%s",
                 "academicYear":"2026",
                 "semester":"春季",
                 "openAt":"%s",
                 "closeAt":"%s",
                 "deptId":%s
               }
               """.formatted(
                code,
                name,
                openAt.format(FORMATTER),
                closeAt.format(FORMATTER),
                deptId == null ? "null" : deptId
        );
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
