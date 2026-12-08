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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SubmissionVersionIntegrationTest {

    private static final String PASSWORD = "Password123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void seedSubmissionData() {
        cleanup();
        Long studentRole = ensureRole("STUDENT", "实习生");
        insertUser(9501L, "version-student", studentRole);
        insertBatch();
    }

    @AfterEach
    void cleanup() {
        List<Long> submissionIds = jdbcTemplate.queryForList(
                "SELECT id FROM material_submission WHERE student_id = 9501",
                Long.class
        );
        for (Long submissionId : submissionIds) {
            jdbcTemplate.update("DELETE FROM material_audit_log WHERE submission_id = ?", submissionId);
            jdbcTemplate.update("DELETE FROM material_version WHERE submission_id = ?", submissionId);
        }
        jdbcTemplate.update("DELETE FROM material_submission WHERE student_id = 9501");
        jdbcTemplate.update("DELETE FROM material_file WHERE uploader_id = 9501");
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id = 9501");
        jdbcTemplate.update("DELETE FROM sys_user WHERE id = 9501");
        jdbcTemplate.update("DELETE FROM intern_batch WHERE id = 9500");
        jdbcTemplate.update("DELETE FROM sys_role WHERE role_code = 'STUDENT' AND NOT EXISTS (SELECT 1 FROM sys_user_role WHERE sys_user_role.role_id = sys_role.id)");
    }

    @Test
    void resubmissionKeepsPreviousVersion() throws Exception {
        String token = login("version-student");
        long materialTypeId = jdbcTemplate.queryForObject(
                "SELECT id FROM material_type_config WHERE material_code = 'INTERNSHIP_MANUAL' AND is_deleted = 0",
                Long.class
        );

        MvcResult created = mockMvc.perform(post("/api/v1/submissions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {
                                   "batchId":9500,
                                   "materialTypeId":%d,
                                   "contentJson":"{\\"text\\":\\"version one\\"}",
                                   "attachmentFileIds":[]
                                 }
                                 """.formatted(materialTypeId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        JsonNode createdBody = objectMapper.readTree(created.getResponse().getContentAsString());
        long submissionId = createdBody.path("data").path("id").asLong();

        long firstFileId = uploadFile(token, "first.pdf", "%PDF-1.4 first");
        mockMvc.perform(post("/api/v1/submissions/" + submissionId + "/submit")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {
                                   "contentJson":"{\\"text\\":\\"version one\\"}",
                                   "attachmentFileIds":[%d]
                                 }
                                 """.formatted(firstFileId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.status").value("PENDING_TEACHER"))
                .andExpect(jsonPath("$.data.currentVersionNo").value(1));

        jdbcTemplate.update(
                "UPDATE material_submission SET status = 'RETURNED_BY_TEACHER' WHERE id = ?",
                submissionId
        );

        long secondFileId = uploadFile(token, "second.pdf", "%PDF-1.4 second");
        mockMvc.perform(put("/api/v1/submissions/" + submissionId + "/draft")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {
                                   "contentJson":"{\\"text\\":\\"version two\\"}",
                                   "attachmentFileIds":[%d]
                                 }
                                 """.formatted(secondFileId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        mockMvc.perform(post("/api/v1/submissions/" + submissionId + "/submit")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {
                                   "contentJson":"{\\"text\\":\\"version two\\"}",
                                   "attachmentFileIds":[%d]
                                 }
                                 """.formatted(secondFileId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.currentVersionNo").value(2));

        MvcResult versionsResult = mockMvc.perform(get("/api/v1/submissions/" + submissionId + "/versions")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andReturn();
        JsonNode versions = objectMapper.readTree(versionsResult.getResponse().getContentAsString()).path("data");
        assertEquals(1, versions.get(0).path("versionNo").asInt());
        assertEquals(2, versions.get(1).path("versionNo").asInt());
        assertTrue(versions.get(0).path("contentJson").asText().contains("version one"));
        assertTrue(versions.get(1).path("contentJson").asText().contains("version two"));
        assertTrue(versions.get(0).path("fileSnapshotJson").asText().contains("first.pdf"));
        assertTrue(versions.get(1).path("fileSnapshotJson").asText().contains("second.pdf"));

        String firstStoredName = jdbcTemplate.queryForObject(
                "SELECT stored_name FROM material_file WHERE id = ?",
                String.class,
                firstFileId
        );
        String secondStoredName = jdbcTemplate.queryForObject(
                "SELECT stored_name FROM material_file WHERE id = ?",
                String.class,
                secondFileId
        );
        assertFalse(firstStoredName.equals(secondStoredName));
        String firstStoragePath = jdbcTemplate.queryForObject(
                "SELECT storage_path FROM material_file WHERE id = ?",
                String.class,
                firstFileId
        );
        String secondStoragePath = jdbcTemplate.queryForObject(
                "SELECT storage_path FROM material_file WHERE id = ?",
                String.class,
                secondFileId
        );
        assertTrue(Files.exists(Paths.get("target", "test-files").resolve(firstStoragePath).normalize()));
        assertTrue(Files.exists(Paths.get("target", "test-files").resolve(secondStoragePath).normalize()));

        mockMvc.perform(put("/api/v1/submissions/" + submissionId + "/versions/1")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                 {"contentJson":"{\\"text\\":\\"overwrite\\"}"}
                                 """))
                .andExpect(status().is4xxClientError());
    }

    private long uploadFile(String token, String fileName, String content) throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                fileName,
                MediaType.APPLICATION_PDF_VALUE,
                content.getBytes(StandardCharsets.UTF_8)
        );
        MvcResult result = mockMvc.perform(multipart("/api/v1/files")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.path("data").path("fileId").asLong();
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

    private void insertBatch() {
        jdbcTemplate.update(
                """
                INSERT INTO intern_batch
                    (id, batch_code, batch_name, academic_year, semester, open_at, close_at,
                     allow_late_submission, status, rule_config, dept_id,
                     create_time, update_time, is_deleted, version)
                VALUES (9500, 'SUB-BATCH', '提交测试批次', '2026', '春季',
                        DATEADD('DAY', -1, CURRENT_TIMESTAMP), DATEADD('DAY', 30, CURRENT_TIMESTAMP),
                        FALSE, 'OPEN', '{}', NULL,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """
        );
    }

    private void insertUser(long id, String username, Long roleId) {
        jdbcTemplate.update(
                """
                INSERT INTO sys_user (id, username, password, real_name, status,
                                      failed_login_attempts, locked_until,
                                      create_time, update_time, is_deleted, version)
                VALUES (?, ?, ?, ?, 'ACTIVE', 0, NULL,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                id, username, new BCryptPasswordEncoder().encode(PASSWORD), username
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
}
