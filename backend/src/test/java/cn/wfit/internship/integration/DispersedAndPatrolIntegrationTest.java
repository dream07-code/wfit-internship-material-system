package cn.wfit.internship.integration;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.dispersed.DispersedService;
import cn.wfit.internship.dispersed.dto.*;
import cn.wfit.internship.internship.InternshipService;
import cn.wfit.internship.internship.dto.InternshipCreateRequest;
import cn.wfit.internship.patrol.PatrolService;
import cn.wfit.internship.patrol.dto.PatrolRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class DispersedAndPatrolIntegrationTest {
    @Autowired private JdbcTemplate jdbc;
    @Autowired private InternshipService internships;
    @Autowired private DispersedService dispersed;
    @Autowired private PatrolService patrols;

    private CurrentUser student, teacher, college;

    @BeforeEach
    void seed() {
        clean();
        dept(9800L, "DISPERSED_COLLEGE", "分散实习学院");
        Long sr = role("STUDENT", "实习生"), tr = role("TEACHER", "指导教师"), cr = role("COLLEGE_ADMIN", "学院管理员");
        perm(tr, "material:audit", "审核材料", "material", "audit");
        user(9801L, "dispersed-student", "分散实习学生", sr, 9800L);
        user(9802L, "dispersed-teacher", "分散实习教师", tr, null);
        user(9803L, "dispersed-college", "分散实习学院管理员", cr, 9800L);
        batch(9800L, "DISPERSED-BATCH");
        jdbc.update("""
            INSERT INTO intern_teacher_student (teacher_id, student_id, batch_id, assigned_at,
              create_time, update_time, is_deleted, version)
            VALUES (9802, 9801, 9800, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
            """);
        jdbc.update("""
            INSERT INTO material_file (id, original_name, stored_name, mime_type, extension,
              size_bytes, sha256, storage_path, uploader_id, create_time, update_time, is_deleted, version)
            VALUES (9800, 'consent.pdf', '9800-consent.pdf', 'application/pdf', 'pdf', 1024,
              '9800', 'test/9800.pdf', 9801, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
            """);
        student = user(9801L, "dispersed-student", "STUDENT", 9800L);
        teacher = user(9802L, "dispersed-teacher", "TEACHER", null);
        college = user(9803L, "dispersed-college", "COLLEGE_ADMIN", 9800L);
    }

    @AfterEach void clean() {
        jdbc.update("DELETE FROM dispersed_letter WHERE application_id IN (SELECT id FROM dispersed_application WHERE student_id = 9801)");
        jdbc.update("DELETE FROM dispersed_application WHERE student_id = 9801");
        jdbc.update("DELETE FROM patrol_record WHERE teacher_id = 9802");
        jdbc.update("DELETE FROM intern_student_info WHERE student_id = 9801");
        jdbc.update("DELETE FROM intern_teacher_student WHERE teacher_id = 9802 OR student_id = 9801");
        jdbc.update("DELETE FROM material_file WHERE id = 9800");
        jdbc.update("DELETE FROM sys_notice WHERE receiver_id IN (9801,9802,9803)");
        jdbc.update("DELETE FROM sys_user_role WHERE user_id IN (9801,9802,9803)");
        jdbc.update("DELETE FROM sys_user WHERE id IN (9801,9802,9803)");
        jdbc.update("DELETE FROM sys_role_permission WHERE role_id IN (SELECT id FROM sys_role WHERE role_code IN ('STUDENT','TEACHER','COLLEGE_ADMIN'))");
        jdbc.update("DELETE FROM sys_permission WHERE permission_code = 'material:audit'");
        jdbc.update("DELETE FROM sys_role WHERE role_code IN ('STUDENT','TEACHER','COLLEGE_ADMIN')");
        jdbc.update("DELETE FROM intern_batch WHERE id = 9800");
        jdbc.update("DELETE FROM sys_dept WHERE id = 9800");
    }

    @Test void fullDispersedAndPatrolFlow() {
        var profile = internships.create(new InternshipCreateRequest(9800L, 9802L, "CENTRALIZED",
            "潍坊示例科技有限公司", "91370000TEST123456X", "潍坊市高新区示范路1号",
            "软件开发", "王导师", "13800000000",
            java.time.LocalDate.of(2026,3,1), java.time.LocalDate.of(2026,6,30)), student);
        assertThat(profile.teacherId()).isEqualTo(9802L);

        var app = dispersed.create(new DispersedApplicationRequest(9800L, "青岛分散实习有限公司",
            "91370200DISPERSED01X", "青岛市崂山区示例路8号", "算法工程师",
            "李导师", "13900000000", 9800L), student);
        assertThat(app.teacherStatus()).isEqualTo("PENDING");
        dispersed.review(app.id(), new DispersedReviewRequest("APPROVED","同意"), teacher, "teacher");
        dispersed.review(app.id(), new DispersedReviewRequest("APPROVED","学院通过"), college, "college");
        assertThat(dispersed.find(app.id(), student).finalStatus()).isEqualTo("APPROVED");
        var letter = dispersed.requestLetter(app.id(), new DispersedLetterRequest("ELECTRONIC"), student);
        assertThat(letter.letterNo()).startsWith("WFIT-");

        var patrol = patrols.create(new PatrolRequest(9800L, 9801L,
            LocalDateTime.of(2026,4,10,10,0), "ONSITE", "青岛市崂山区", "学生按时到岗", null), teacher);
        assertThat(patrol.studentId()).isEqualTo(9801L);
        assertThat(patrols.list(1,20,teacher).items()).extracting(r -> r.id()).contains(patrol.id());
    }

    private CurrentUser user(Long id, String username, String role, Long dept) {
        return new CurrentUser(id, username, role, dept, "COLLEGE_ADMIN".equals(role) ? dept : null, Set.of("material:audit"));
    }
    private void dept(Long id, String code, String name) {
        jdbc.update("INSERT INTO sys_dept (id,dept_code,dept_name,dept_type,parent_id,sort_order,status,create_time,update_time,is_deleted,version) VALUES (?,?,?,'COLLEGE',NULL,1,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0,0)", id, code, name);
    }
    private Long role(String code, String name) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM sys_role WHERE role_code=? AND is_deleted=0", Long.class, code);
        if (!ids.isEmpty()) return ids.get(0);
        jdbc.update("INSERT INTO sys_role (role_code,role_name,data_scope,status,create_time,update_time,is_deleted,version) VALUES (?,?,?,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0,0)", code, name, code.equals("SCHOOL_ADMIN")?"ALL":"SELF");
        return jdbc.queryForObject("SELECT id FROM sys_role WHERE role_code=? AND is_deleted=0", Long.class, code);
    }
    private void perm(Long roleId, String code, String name, String resource, String action) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sys_permission WHERE permission_code=? AND is_deleted=0", Integer.class, code);
        if (n == null || n == 0) jdbc.update("INSERT INTO sys_permission (permission_code,permission_name,resource,action,status,create_time,update_time,is_deleted,version) VALUES (?,?,?,?, 'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0,0)", code, name, resource, action);
        Long pid = jdbc.queryForObject("SELECT id FROM sys_permission WHERE permission_code=? AND is_deleted=0", Long.class, code);
        jdbc.update("INSERT INTO sys_role_permission (role_id,permission_id,create_time,update_time,is_deleted,version) SELECT ?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0,0 WHERE NOT EXISTS (SELECT 1 FROM sys_role_permission WHERE role_id=? AND permission_id=? AND is_deleted=0)", roleId, pid, roleId, pid);
    }
    private void user(Long id, String username, String realName, Long roleId, Long deptId) {
        jdbc.update("INSERT INTO sys_user (id,username,password,real_name,student_no,dept_id,status,failed_login_attempts,create_time,update_time,is_deleted,version) VALUES (?,?,?,?,?,?,'ACTIVE',0,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0,0)", id, username, new BCryptPasswordEncoder().encode("Password123!"), realName, username.toUpperCase(), deptId);
        jdbc.update("INSERT INTO sys_user_role (user_id,role_id,create_time,update_time,is_deleted,version) VALUES (?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0,0)", id, roleId);
    }
    private void batch(Long id, String code) {
        jdbc.update("INSERT INTO intern_batch (id,batch_code,batch_name,academic_year,semester,open_at,close_at,allow_late_submission,status,create_time,update_time,is_deleted,version) VALUES (?,?,?,'2026届','春季学期',CURRENT_TIMESTAMP,TIMESTAMP '2027-01-01 00:00:00',TRUE,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,0,0)", id, code, "2026届毕业生实习");
    }
}
