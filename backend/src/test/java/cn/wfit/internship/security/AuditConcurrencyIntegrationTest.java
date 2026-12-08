package cn.wfit.internship.security;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.material.AuditService;
import cn.wfit.internship.material.SubmissionService;
import cn.wfit.internship.material.dto.AuditDecisionRequest;
import cn.wfit.internship.material.dto.SubmissionCreateRequest;
import cn.wfit.internship.material.dto.SubmissionResponse;
import cn.wfit.internship.material.dto.SubmissionUpdateRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class AuditConcurrencyIntegrationTest {

    @Autowired
    private SubmissionService submissionService;

    @Autowired
    private AuditService auditService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private CurrentUser student;
    private CurrentUser teacher;
    private long submissionId;

    @BeforeEach
    void seedPendingSubmission() {
        cleanup();
        Long studentRole = ensureRole("STUDENT", "实习生");
        Long teacherRole = ensureRole("TEACHER", "指导教师");
        ensurePermission(teacherRole, "material:audit", "审核材料", "material", "audit");
        insertDept(9860L, "CONCURRENCY_COLLEGE", "并发审核学院");
        insertUser(9861L, "concurrency-student", "并发学生", 9860L, studentRole);
        insertUser(9862L, "concurrency-teacher", "并发教师", 9860L, teacherRole);
        insertBatch(9860L, "CONCURRENCY-BATCH");
        jdbcTemplate.update(
                """
                INSERT INTO intern_teacher_student
                    (teacher_id, student_id, batch_id, assigned_at, create_time, update_time, is_deleted, version)
                VALUES (9862, 9861, 9860, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """
        );

        student = new CurrentUser(9861L, "concurrency-student", "STUDENT", 9860L, null, Set.of());
        teacher = new CurrentUser(9862L, "concurrency-teacher", "TEACHER", 9860L, null, Set.of("material:audit"));
        long materialTypeId = jdbcTemplate.queryForObject(
                "SELECT id FROM material_type_config WHERE material_code = 'INTERNSHIP_MANUAL' AND is_deleted = 0",
                Long.class
        );
        SubmissionResponse created = submissionService.createDraft(
                new SubmissionCreateRequest(9860L, materialTypeId, "{\"text\":\"concurrency\"}", List.of()),
                student
        );
        submissionService.submit(created.id(),
                new SubmissionUpdateRequest("{\"text\":\"concurrency\"}", List.of()), student);
        submissionId = created.id();
    }

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("DELETE FROM sys_notice WHERE business_id = " + submissionId);
        jdbcTemplate.update("DELETE FROM material_audit_log WHERE submission_id = " + submissionId);
        jdbcTemplate.update("DELETE FROM material_version WHERE submission_id = " + submissionId);
        jdbcTemplate.update("DELETE FROM material_submission WHERE id = " + submissionId);
        jdbcTemplate.update("DELETE FROM intern_teacher_student WHERE teacher_id = 9862");
        jdbcTemplate.update("DELETE FROM intern_batch WHERE id = 9860");
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN (9861, 9862)");
        jdbcTemplate.update("DELETE FROM sys_operation_log WHERE actor_id IN (9861, 9862)");
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (9861, 9862)");
        jdbcTemplate.update("DELETE FROM sys_role_permission WHERE permission_id IN (SELECT id FROM sys_permission WHERE permission_code = 'material:audit')");
        jdbcTemplate.update("DELETE FROM sys_permission WHERE permission_code = 'material:audit'");
        jdbcTemplate.update("DELETE FROM sys_dept WHERE id = 9860");
        jdbcTemplate.update("DELETE FROM sys_role WHERE role_code IN ('STUDENT', 'TEACHER') AND NOT EXISTS (SELECT 1 FROM sys_user_role WHERE sys_user_role.role_id = sys_role.id)");
    }

    @Test
    void concurrentApprovalAllowsExactlyOneWinner() throws Exception {
        Callable<String> approve = () -> {
            try {
                auditService.approve(submissionId, new AuditDecisionRequest(1, null), teacher);
                return "success";
            } catch (AppException exception) {
                return "code:" + exception.getCode();
            }
        };

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Future<String>> futures = new ArrayList<>();
            futures.add(executor.submit(approve));
            futures.add(executor.submit(approve));
            List<String> results = new ArrayList<>();
            for (Future<String> future : futures) {
                results.add(future.get());
            }
            long successes = results.stream().filter("success"::equals).count();
            long conflicts = results.stream().filter("code:40900"::equals).count();
            assertEquals(1, successes, "exactly one approval should win: " + results);
            assertEquals(1, conflicts, "loser must receive 40900: " + results);
        } finally {
            executor.shutdownNow();
        }

        Integer approveLogs = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM material_audit_log WHERE submission_id = ? AND action = 'APPROVE'",
                Integer.class,
                submissionId
        );
        assertEquals(1, approveLogs);
        String status = jdbcTemplate.queryForObject(
                "SELECT status FROM material_submission WHERE id = ?",
                String.class,
                submissionId
        );
        assertTrue(List.of("PENDING_COLLEGE", "PENDING_PAPER_CHECK", "ARCHIVED").contains(status));
    }

    private void insertDept(long id, String code, String name) {
        jdbcTemplate.update(
                """
                INSERT INTO sys_dept (id, parent_id, dept_code, dept_name, dept_type, sort_order, status,
                                      create_time, update_time, is_deleted, version)
                VALUES (?, NULL, ?, ?, 'COLLEGE', 0, 'ACTIVE',
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """, id, code, name);
    }

    private void insertUser(long id, String username, String realName, Long deptId, Long roleId) {
        jdbcTemplate.update(
                """
                INSERT INTO sys_user (id, username, password, real_name, dept_id, status,
                                      failed_login_attempts, locked_until,
                                      create_time, update_time, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, 'ACTIVE', 0, NULL,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """, id, username,
                new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode("Password123!"),
                realName, deptId);
        jdbcTemplate.update(
                """
                INSERT INTO sys_user_role (user_id, role_id, create_time, update_time, is_deleted, version)
                VALUES (?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """, id, roleId);
    }

    private void insertBatch(long id, String code) {
        jdbcTemplate.update(
                """
                INSERT INTO intern_batch
                    (id, batch_code, batch_name, academic_year, semester, open_at, close_at,
                     allow_late_submission, status, rule_config, dept_id,
                     create_time, update_time, is_deleted, version)
                VALUES (?, ?, '并发审核批次', '2026', '春季', '2026-01-01 00:00:00', '2026-12-31 23:59:59',
                        FALSE, 'OPEN', '{}', NULL,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """, id, code);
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
