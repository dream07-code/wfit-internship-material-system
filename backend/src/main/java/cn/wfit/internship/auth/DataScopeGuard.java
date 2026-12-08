package cn.wfit.internship.auth;

import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.exception.AppException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class DataScopeGuard {

    private final JdbcTemplate jdbcTemplate;

    public DataScopeGuard(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void assertStudentAccess(CurrentUser currentUser, long studentId) {
        requireUser(currentUser);
        switch (currentUser.primaryRole()) {
            case "STUDENT" -> {
                if (!currentUser.id().equals(studentId)) {
                    throw forbidden();
                }
            }
            case "TEACHER" -> {
                Integer assigned = jdbcTemplate.queryForObject(
                        """
                        SELECT COUNT(*)
                        FROM intern_teacher_student
                        WHERE teacher_id = ? AND student_id = ? AND is_deleted = 0
                        """,
                        Integer.class,
                        currentUser.id(),
                        studentId
                );
                if (assigned == null || assigned == 0) {
                    throw forbidden();
                }
            }
            case "COLLEGE_ADMIN" -> assertStudentInManagedDept(currentUser, studentId);
            case "SCHOOL_ADMIN" -> {
                // School administrators can access all student records.
            }
            default -> throw forbidden();
        }
    }

    public void assertDeptAccess(CurrentUser currentUser, long deptId) {
        requireUser(currentUser);
        switch (currentUser.primaryRole()) {
            case "COLLEGE_ADMIN" -> {
                if (currentUser.managedDeptId() == null || !currentUser.managedDeptId().equals(deptId)) {
                    throw forbidden();
                }
            }
            case "SCHOOL_ADMIN" -> {
                // School administrators can access all departments.
            }
            default -> throw forbidden();
        }
    }

    private void assertStudentInManagedDept(CurrentUser currentUser, long studentId) {
        Long studentDeptId = jdbcTemplate.queryForObject(
                "SELECT dept_id FROM sys_user WHERE id = ? AND is_deleted = 0",
                Long.class,
                studentId
        );
        if (studentDeptId == null
                || currentUser.managedDeptId() == null
                || !currentUser.managedDeptId().equals(studentDeptId)) {
            throw forbidden();
        }
    }

    private void requireUser(CurrentUser currentUser) {
        if (currentUser == null || currentUser.id() == null) {
            throw new AppException(ApiResponse.UNAUTHORIZED, "authentication required");
        }
    }

    private AppException forbidden() {
        return new AppException(ApiResponse.FORBIDDEN, "access denied for current data scope");
    }
}
