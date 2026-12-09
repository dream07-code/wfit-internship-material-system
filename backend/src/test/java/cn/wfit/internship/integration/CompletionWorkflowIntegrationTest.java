package cn.wfit.internship.integration;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.award.AwardService;
import cn.wfit.internship.award.dto.AwardApplicationRequest;
import cn.wfit.internship.award.dto.AwardApplicationResponse;
import cn.wfit.internship.award.dto.AwardPublicityRequest;
import cn.wfit.internship.award.dto.AwardReviewRequest;
import cn.wfit.internship.award.dto.AwardRuleRequest;
import cn.wfit.internship.material.AuditService;
import cn.wfit.internship.material.MaterialTypeService;
import cn.wfit.internship.material.SubmissionService;
import cn.wfit.internship.material.dto.AuditDecisionRequest;
import cn.wfit.internship.material.dto.MaterialTypeConfigDto;
import cn.wfit.internship.material.dto.SubmissionCreateRequest;
import cn.wfit.internship.material.dto.SubmissionResponse;
import cn.wfit.internship.material.dto.SubmissionUpdateRequest;
import cn.wfit.internship.paper.PaperCheckService;
import cn.wfit.internship.paper.dto.PaperCheckRequest;
import cn.wfit.internship.report.ReportService;
import cn.wfit.internship.score.ScoreService;
import cn.wfit.internship.score.dto.ScoreInputRequest;
import cn.wfit.internship.score.dto.ScoreReviewRequest;
import cn.wfit.internship.score.dto.ScoreResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class CompletionWorkflowIntegrationTest {

    private static final String PASSWORD = "Password123!";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SubmissionService submissionService;

    @Autowired
    private AuditService auditService;

    @Autowired
    private PaperCheckService paperCheckService;

    @Autowired
    private ScoreService scoreService;

    @Autowired
    private AwardService awardService;

    @Autowired
    private ReportService reportService;

    @Autowired
    private MaterialTypeService materialTypeService;

    private CurrentUser student;
    private CurrentUser teacher;
    private CurrentUser college;
    private CurrentUser school;

    @BeforeEach
    void seed() {
        cleanup();
        insertDept(9900L, "COMPLETION_COLLEGE", "完成流程学院");
        Long studentRole = ensureRole("STUDENT", "实习生");
        Long teacherRole = ensureRole("TEACHER", "指导教师");
        Long collegeRole = ensureRole("COLLEGE_ADMIN", "学院管理员");
        Long schoolRole = ensureRole("SCHOOL_ADMIN", "学校管理员");

        ensurePermission(teacherRole, "score:input", "录入成绩", "score", "input");
        ensurePermission(teacherRole, "award:apply", "申报评优", "award", "apply");
        ensurePermission(collegeRole, "material:college-audit", "学院复核", "material", "college-audit");
        ensurePermission(collegeRole, "score:college-review", "学院复核成绩", "score", "college-review");
        ensurePermission(collegeRole, "award:college-review", "学院评优复核", "award", "college-review");
        ensurePermission(schoolRole, "score:school-review", "学校复核成绩", "score", "school-review");
        ensurePermission(schoolRole, "score:publish", "发布成绩", "score", "publish");
        ensurePermission(schoolRole, "award:school-review", "学校评优复核", "award", "school-review");
        ensurePermission(schoolRole, "award:manage", "管理评优规则", "award", "manage");
        ensurePermission(schoolRole, "award:publicity", "发布评优公示", "award", "publicity");

        insertUser(9901L, "completion-student", "流程学生", studentRole, Set.of());
        insertUser(9902L, "completion-teacher", "流程教师", teacherRole, Set.of("score:input", "award:apply"));
        insertUser(9903L, "completion-college", "流程学院管理员", collegeRole,
                Set.of("material:college-audit", "score:college-review", "award:college-review"));
        insertUser(9904L, "completion-school", "流程学校管理员", schoolRole,
                Set.of("score:school-review", "score:publish", "award:school-review",
                        "award:manage", "award:publicity"));
        insertBatch(9900L, "COMPLETION-BATCH");
        jdbcTemplate.update(
                """
                INSERT INTO intern_teacher_student
                    (teacher_id, student_id, batch_id, assigned_at, create_time, update_time, is_deleted, version)
                VALUES (9902, 9901, 9900, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """
        );

        student = currentUser(9901L, "completion-student", "STUDENT", 9900L, null, Set.of());
        teacher = currentUser(9902L, "completion-teacher", "TEACHER", 9900L, null,
                Set.of("score:input", "award:apply"));
        college = currentUser(9903L, "completion-college", "COLLEGE_ADMIN", 9900L, 9900L,
                Set.of("material:college-audit", "score:college-review", "award:college-review"));
        school = currentUser(9904L, "completion-school", "SCHOOL_ADMIN", null, null,
                Set.of("score:school-review", "score:publish", "award:school-review",
                        "award:manage", "award:publicity"));
    }

    @AfterEach
    void cleanup() {
        jdbcTemplate.update("DELETE FROM award_publicity WHERE batch_id = 9900");
        jdbcTemplate.update("DELETE FROM award_application WHERE batch_id = 9900");
        jdbcTemplate.update("DELETE FROM award_rule WHERE batch_id = 9900");
        jdbcTemplate.update("DELETE FROM score_change_log WHERE score_id IN (SELECT id FROM intern_score_detail WHERE batch_id = 9900)");
        jdbcTemplate.update("DELETE FROM intern_score_detail WHERE batch_id = 9900");
        jdbcTemplate.update("DELETE FROM paper_check_record WHERE submission_id IN (SELECT id FROM material_submission WHERE student_id = 9901)");
        jdbcTemplate.update("DELETE FROM material_audit_log WHERE submission_id IN (SELECT id FROM material_submission WHERE student_id = 9901)");
        jdbcTemplate.update("DELETE FROM material_version WHERE submission_id IN (SELECT id FROM material_submission WHERE student_id = 9901)");
        jdbcTemplate.update("DELETE FROM material_submission WHERE student_id = 9901");
        jdbcTemplate.update("DELETE FROM intern_teacher_student WHERE teacher_id = 9902");
        jdbcTemplate.update("DELETE FROM intern_batch WHERE id = 9900");
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id IN (9901, 9902, 9903, 9904)");
        jdbcTemplate.update("DELETE FROM sys_user WHERE id IN (9901, 9902, 9903, 9904)");
        jdbcTemplate.update("DELETE FROM sys_permission WHERE permission_code IN (" +
                "'score:input','score:college-review','score:school-review','score:publish'," +
                "'award:apply','award:college-review','award:school-review','award:manage','award:publicity')");
        jdbcTemplate.update("DELETE FROM sys_dept WHERE id = 9900");
        jdbcTemplate.update("DELETE FROM sys_role WHERE role_code IN ('STUDENT','TEACHER','COLLEGE_ADMIN','SCHOOL_ADMIN') " +
                "AND NOT EXISTS (SELECT 1 FROM sys_user_role WHERE sys_user_role.role_id = sys_role.id)");
    }

    @Test
    void completeMaterialScoreAwardAndReportWorkflow() throws Exception {
        MaterialTypeConfigDto materialType = materialTypeService.findByCode("INTERNSHIP_MANUAL");
        assertThat(materialType).isNotNull();

        SubmissionResponse submission = submissionService.createDraft(
                new SubmissionCreateRequest(9900L, materialType.id(),
                        "{\"text\":\"完成流程测试材料\"}", List.of()),
                student
        );
        submissionService.submit(submission.id(),
                new SubmissionUpdateRequest("{\"text\":\"完成流程测试材料\"}", List.of()), student);

        SubmissionResponse afterTeacher = auditService.approve(
                submission.id(), new AuditDecisionRequest(1, "教师通过"), teacher);
        assertThat(afterTeacher.status()).isEqualTo("PENDING_COLLEGE");

        SubmissionResponse afterCollege = auditService.approve(
                submission.id(), new AuditDecisionRequest(1, "学院通过"), college);
        assertThat(afterCollege.status()).isEqualTo("PENDING_PAPER_CHECK");

        SubmissionResponse archived = paperCheckService.check(
                submission.id(), new PaperCheckRequest(1, "MATCH", null), college);
        assertThat(archived.status()).isEqualTo("ARCHIVED");
        assertThat(archived.ruleSnapshot()).isNotBlank();

        assertThat(paperCheckService.listArchived(1, 20, null, college).items())
                .extracting(item -> item.id())
                .contains(submission.id());

        ScoreResponse score = scoreService.input(
                new ScoreInputRequest(9901L, 9900L,
                        new BigDecimal("85"), new BigDecimal("90"), new BigDecimal("88")),
                teacher
        );
        assertThat(score.totalScore()).isEqualByComparingTo("87.90");
        assertThat(score.scoreLevel()).isEqualTo("良好");

        score = scoreService.review(score.id(),
                new ScoreReviewRequest("APPROVED", "学院通过"), college, "college");
        assertThat(score.collegeStatus()).isEqualTo("APPROVED");

        score = scoreService.review(score.id(),
                new ScoreReviewRequest("APPROVED", "学校通过"), school, "school");
        assertThat(score.schoolStatus()).isEqualTo("APPROVED");

        score = scoreService.publish(score.id(), school);
        assertThat(score.publishStatus()).isEqualTo("PUBLISHED");

        awardService.createRule(new AwardRuleRequest(
                9900L, "EXCELLENT_STUDENT",
                "{\"minTotalScore\":80}",
                "{\"quota\":10}",
                5,
                "ACTIVE"
        ), school);

        AwardApplicationResponse application = awardService.createApplication(
                new AwardApplicationRequest("EXCELLENT_STUDENT", 9901L, 9900L,
                        "成绩优秀，申请优秀实习生", null, "教师推荐"),
                teacher
        );
        application = awardService.review(application.id(),
                new AwardReviewRequest("APPROVED", 1, "学院推荐"), college, "college");
        assertThat(application.collegeStatus()).isEqualTo("APPROVED");

        application = awardService.review(application.id(),
                new AwardReviewRequest("APPROVED", null, "学校确认"), school, "school");
        assertThat(application.finalStatus()).isEqualTo("SELECTED");

        awardService.createPublicity(new AwardPublicityRequest(
                9900L, "AWARD_PUBLICITY", "优秀实习生公示",
                "流程测试评优公示内容",
                LocalDateTime.now().minusHours(1),
                LocalDateTime.now().plusDays(5)
        ), school);
        awardService.publishPublicity(
                jdbcTemplate.queryForObject(
                        "SELECT MAX(id) FROM award_publicity WHERE batch_id = 9900",
                        Long.class
                ),
                school
        );

        var summary = reportService.summary(school);
        assertThat(summary.submissions()).isGreaterThanOrEqualTo(1);
        assertThat(summary.publishedScores()).isGreaterThanOrEqualTo(1);
        assertThat(summary.selectedAwards()).isGreaterThanOrEqualTo(1);

        byte[] xlsx = reportService.exportXlsx("summary", school);
        assertThat(xlsx).isNotEmpty();
        assertThat(xlsx[0]).isEqualTo((byte) 'P');
        assertThat(xlsx[1]).isEqualTo((byte) 'K');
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
                VALUES (?, ?, '完成流程批次', '2026', '春季',
                        DATEADD('DAY', -1, CURRENT_TIMESTAMP), DATEADD('DAY', 30, CURRENT_TIMESTAMP),
                        FALSE, 'OPEN', '{}', 9900,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                id, code
        );
    }

    private void insertUser(long id, String username, String realName, Long roleId, Set<String> permissions) {
        jdbcTemplate.update(
                """
                INSERT INTO sys_user (id, username, password, real_name, dept_id, status,
                                      failed_login_attempts, locked_until,
                                      create_time, update_time, is_deleted, version)
                VALUES (?, ?, ?, ?, 9900, 'ACTIVE', 0, NULL,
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

    private CurrentUser currentUser(Long id, String username, String role, Long deptId,
                                     Long managedDeptId, Set<String> permissions) {
        return new CurrentUser(id, username, role, deptId, managedDeptId, permissions);
    }

    private Long ensureRole(String roleCode, String roleName) {
        var existing = jdbcTemplate.queryForList(
                "SELECT id FROM sys_role WHERE role_code = ? AND is_deleted = 0",
                Long.class, roleCode
        );
        if (!existing.isEmpty()) {
            return existing.get(0);
        }
        jdbcTemplate.update(
                """
                INSERT INTO sys_role (role_code, role_name, data_scope, status,
                                      create_time, update_time, is_deleted, version)
                VALUES (?, ?, 'SELF', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                roleCode, roleName
        );
        return jdbcTemplate.queryForObject(
                "SELECT id FROM sys_role WHERE role_code = ? AND is_deleted = 0",
                Long.class, roleCode
        );
    }

    private void ensurePermission(Long roleId, String code, String name, String resource, String action) {
        var existing = jdbcTemplate.queryForList(
                "SELECT id FROM sys_permission WHERE permission_code = ? AND is_deleted = 0",
                Long.class, code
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
                    Long.class, code
            );
        } else {
            permissionId = existing.get(0);
        }
        var links = jdbcTemplate.queryForList(
                "SELECT id FROM sys_role_permission WHERE role_id = ? AND permission_id = ? AND is_deleted = 0",
                Long.class, roleId, permissionId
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