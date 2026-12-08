package cn.wfit.internship.demo;

import cn.wfit.internship.auth.AuthService;
import cn.wfit.internship.auth.dto.LoginRequest;
import cn.wfit.internship.auth.dto.LoginResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(properties = "spring.profiles.active=demo")
class DemoDataIntegrationTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void demoSeedSupportsMainTour() {
        for (String username : new String[]{"student01", "teacher01", "college01", "admin01"}) {
            LoginResponse response = authService.login(new LoginRequest(username, "Demo@123456"));
            assertNotNull(response.accessToken());
            assertEquals(username, response.user().username());
        }

        Long materialCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM material_type_config WHERE is_deleted = 0",
                Long.class
        );
        assertEquals(7L, materialCount);

        Long submissionId = jdbcTemplate.queryForObject(
                """
                SELECT s.id
                FROM material_submission s
                JOIN sys_user u ON u.id = s.student_id
                WHERE u.username = 'student01' AND s.is_deleted = 0
                ORDER BY s.id DESC LIMIT 1
                """,
                Long.class
        );
        assertNotNull(submissionId);

        Integer versionCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM material_version WHERE submission_id = ? AND is_deleted = 0",
                Integer.class,
                submissionId
        );
        assertEquals(2, versionCount);

        Integer returnCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*) FROM material_audit_log
                WHERE submission_id = ? AND action = 'RETURN'
                """,
                Integer.class,
                submissionId
        );
        assertEquals(1, returnCount);

        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM material_submission WHERE id = ?",
                String.class,
                submissionId
        );
        assertEquals("PENDING_TEACHER", status);
    }
}
