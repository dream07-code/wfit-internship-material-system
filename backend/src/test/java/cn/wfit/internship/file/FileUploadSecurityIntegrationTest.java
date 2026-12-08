package cn.wfit.internship.file;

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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FileUploadSecurityIntegrationTest {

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
        Long teacherRole = ensureRole("TEACHER", "指导教师");
        insertUser(9401L, "file-owner", studentRole);
        insertUser(9402L, "file-other", studentRole);
        insertUser(9403L, "file-teacher", teacherRole);
        jdbcTemplate.update(
                """
                INSERT INTO intern_teacher_student
                    (teacher_id, student_id, batch_id, assigned_at, create_time, update_time, is_deleted, version)
                VALUES (9403, 9401, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """
        );
    }

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("DELETE FROM intern_teacher_student WHERE teacher_id = 9403");
        jdbcTemplate.update("DELETE FROM material_file WHERE uploader_id IN (9401, 9402, 9403)");
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN (9401, 9402, 9403)");
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (9401, 9402, 9403)");
        jdbcTemplate.update("DELETE FROM sys_role WHERE role_code IN ('STUDENT', 'TEACHER') AND NOT EXISTS (SELECT 1 FROM sys_user_role WHERE sys_user_role.role_id = sys_role.id)");
    }

    @Test
    void dangerousOrMismatchedFilesAreRejected() throws Exception {
        String ownerToken = login("file-owner");

        uploadExpectingRejection(ownerToken, "malware.exe", "MZ-not-an-executable", "application/octet-stream");
        uploadExpectingRejection(ownerToken, "script.sh", "#!/bin/sh\necho hi", "text/x-shellscript");
        uploadExpectingRejection(ownerToken, "mismatch.pdf", "this is not a pdf", "application/pdf");
        uploadExpectingRejection(ownerToken, "oversize.pdf",
                "%PDF-1.4\n" + "x".repeat(1048577), "application/pdf");
        uploadExpectingRejection(ownerToken, "mismatched-mime.pdf", "%PDF-1.4 mismatch", "application/x-msdownload");

        Integer rejectedRows = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM material_file
                WHERE original_name IN ('malware.exe', 'script.sh', 'mismatch.pdf',
                                        'oversize.pdf', 'mismatched-mime.pdf')
                """,
                Integer.class
        );
        org.junit.jupiter.api.Assertions.assertEquals(0, rejectedRows);

        MockMultipartFile validFile = new MockMultipartFile(
                "file",
                "hello.pdf",
                MediaType.APPLICATION_PDF_VALUE,
                "%PDF-1.4 valid".getBytes(StandardCharsets.UTF_8)
        );
        MvcResult uploaded = mockMvc.perform(multipart("/api/v1/files")
                        .file(validFile)
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.fileName").value("hello.pdf"))
                .andExpect(jsonPath("$.data.size").value(validFile.getSize()))
                .andExpect(jsonPath("$.data.sha256").isNotEmpty())
                .andReturn();

        JsonNode body = objectMapper.readTree(uploaded.getResponse().getContentAsString());
        long fileId = body.path("data").path("fileId").asLong();

        String storedName = jdbcTemplate.queryForObject(
                "SELECT stored_name FROM material_file WHERE id = ?",
                String.class,
                fileId
        );
        String storagePath = jdbcTemplate.queryForObject(
                "SELECT storage_path FROM material_file WHERE id = ?",
                String.class,
                fileId
        );
        assertFalse(storedName.equals("hello.pdf"));
        Path storedFile = Paths.get("target", "test-files").resolve(storagePath).normalize();
        assertTrue(Files.exists(storedFile));

        String otherToken = login("file-other");
        mockMvc.perform(get("/api/v1/files/" + fileId + "/download")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(40300));

        String teacherToken = login("file-teacher");
        mockMvc.perform(get("/api/v1/files/" + fileId + "/download")
                        .header("Authorization", "Bearer " + teacherToken))
                .andExpect(status().isOk());
    }

    private void uploadExpectingRejection(String token, String fileName, String content, String contentType)
            throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                fileName,
                contentType,
                content.getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/v1/files")
                        .file(file)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value(42200));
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
