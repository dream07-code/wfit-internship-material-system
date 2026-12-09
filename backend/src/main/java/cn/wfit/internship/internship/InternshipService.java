package cn.wfit.internship.internship;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.internship.dto.InternshipResponse;
import cn.wfit.internship.internship.dto.InternshipUpdateRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class InternshipService {

    private final JdbcTemplate jdbcTemplate;

    public InternshipService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public PageResponse<InternshipResponse> list(int page, int pageSize, CurrentUser currentUser) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 200);

        String scopeSql;
        Object[] scopeArgs;
        switch (currentUser.primaryRole()) {
            case "STUDENT" -> {
                scopeSql = " AND i.student_id = ?";
                scopeArgs = new Object[]{currentUser.id()};
            }
            case "TEACHER" -> {
                scopeSql = " AND EXISTS (SELECT 1 FROM intern_teacher_student ts WHERE ts.student_id = i.student_id AND ts.teacher_id = ? AND ts.is_deleted = 0)";
                scopeArgs = new Object[]{currentUser.id()};
            }
            case "COLLEGE_ADMIN" -> {
                scopeSql = " AND u.dept_id = ?";
                scopeArgs = new Object[]{currentUser.managedDeptId()};
            }
            case "SCHOOL_ADMIN" -> {
                scopeSql = "";
                scopeArgs = new Object[]{};
            }
            default -> {
                scopeSql = " AND 1 = 0";
                scopeArgs = new Object[]{};
            }
        }

        Long total = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM intern_student_info i
                JOIN sys_user u ON u.id = i.student_id AND u.is_deleted = 0
                WHERE i.is_deleted = 0
                """ + scopeSql,
                Long.class,
                scopeArgs
        );

        List<InternshipResponse> items = jdbcTemplate.query(
                """
                SELECT i.id, i.student_id, su.real_name AS student_name, su.student_no,
                       i.batch_id, b.batch_name, i.teacher_id, tu.real_name AS teacher_name,
                       i.intern_type, i.unit_name, i.unit_credit_code, i.unit_address,
                       i.position, i.enterprise_mentor, i.mentor_phone,
                       i.start_date, i.end_date, i.score_status
                FROM intern_student_info i
                JOIN sys_user u ON u.id = i.student_id AND u.is_deleted = 0
                JOIN sys_user su ON su.id = i.student_id AND su.is_deleted = 0
                LEFT JOIN sys_user tu ON tu.id = i.teacher_id AND tu.is_deleted = 0
                LEFT JOIN intern_batch b ON b.id = i.batch_id AND b.is_deleted = 0
                WHERE i.is_deleted = 0
                """ + scopeSql + " " + """
                ORDER BY i.id
                LIMIT ? OFFSET ?
                """,
                (rs, rowNum) -> new InternshipResponse(
                        rs.getLong("id"),
                        rs.getLong("student_id"),
                        rs.getString("student_name"),
                        rs.getString("student_no"),
                        rs.getLong("batch_id"),
                        rs.getString("batch_name"),
                        (Long) rs.getObject("teacher_id"),
                        rs.getString("teacher_name"),
                        rs.getString("intern_type"),
                        rs.getString("unit_name"),
                        rs.getString("unit_credit_code"),
                        rs.getString("unit_address"),
                        rs.getString("position"),
                        rs.getString("enterprise_mentor"),
                        rs.getString("mentor_phone"),
                        rs.getDate("start_date") == null ? null : rs.getDate("start_date").toLocalDate(),
                        rs.getDate("end_date") == null ? null : rs.getDate("end_date").toLocalDate(),
                        rs.getString("score_status")
                ),
                appendScopeArgs(scopeArgs, safeSize, (safePage - 1) * safeSize)
        );

        return PageResponse.of(items, total == null ? 0 : total, safePage, safeSize);
    }

    public InternshipResponse update(Long id, InternshipUpdateRequest request, CurrentUser currentUser) {
        InternshipResponse existing = find(id);
        if (existing == null) {
            throw new AppException(ApiResponse.NOT_FOUND, "internship record not found");
        }
        assertWriteAccess(existing, currentUser);

        if (request.internType() != null
                && !List.of("CENTRALIZED", "DISPERSED").contains(request.internType())) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "invalid intern type");
        }

        jdbcTemplate.update(
                """
                UPDATE intern_student_info
                SET teacher_id = COALESCE(?, teacher_id),
                    intern_type = COALESCE(?, intern_type),
                    unit_name = COALESCE(?, unit_name),
                    unit_credit_code = COALESCE(?, unit_credit_code),
                    unit_address = COALESCE(?, unit_address),
                    position = COALESCE(?, position),
                    enterprise_mentor = COALESCE(?, enterprise_mentor),
                    mentor_phone = COALESCE(?, mentor_phone),
                    start_date = COALESCE(?, start_date),
                    end_date = COALESCE(?, end_date),
                    update_time = CURRENT_TIMESTAMP,
                    updated_by = ?
                WHERE id = ? AND is_deleted = 0
                """,
                request.teacherId(),
                request.internType(),
                request.unitName(),
                request.unitCreditCode(),
                request.unitAddress(),
                request.position(),
                request.enterpriseMentor(),
                request.mentorPhone(),
                request.startDate(),
                request.endDate(),
                currentUser.id(),
                id
        );
        return find(id);
    }

    public InternshipResponse find(Long id) {
        if (id == null) {
            return null;
        }
        List<InternshipResponse> records = jdbcTemplate.query(
                """
                SELECT i.id, i.student_id, su.real_name AS student_name, su.student_no,
                       i.batch_id, b.batch_name, i.teacher_id, tu.real_name AS teacher_name,
                       i.intern_type, i.unit_name, i.unit_credit_code, i.unit_address,
                       i.position, i.enterprise_mentor, i.mentor_phone,
                       i.start_date, i.end_date, i.score_status
                FROM intern_student_info i
                JOIN sys_user su ON su.id = i.student_id AND su.is_deleted = 0
                LEFT JOIN sys_user tu ON tu.id = i.teacher_id AND tu.is_deleted = 0
                LEFT JOIN intern_batch b ON b.id = i.batch_id AND b.is_deleted = 0
                WHERE i.id = ? AND i.is_deleted = 0
                """,
                (rs, rowNum) -> new InternshipResponse(
                        rs.getLong("id"),
                        rs.getLong("student_id"),
                        rs.getString("student_name"),
                        rs.getString("student_no"),
                        rs.getLong("batch_id"),
                        rs.getString("batch_name"),
                        (Long) rs.getObject("teacher_id"),
                        rs.getString("teacher_name"),
                        rs.getString("intern_type"),
                        rs.getString("unit_name"),
                        rs.getString("unit_credit_code"),
                        rs.getString("unit_address"),
                        rs.getString("position"),
                        rs.getString("enterprise_mentor"),
                        rs.getString("mentor_phone"),
                        rs.getDate("start_date") == null ? null : rs.getDate("start_date").toLocalDate(),
                        rs.getDate("end_date") == null ? null : rs.getDate("end_date").toLocalDate(),
                        rs.getString("score_status")
                ),
                id
        );
        return records.isEmpty() ? null : records.get(0);
    }

    private void assertWriteAccess(InternshipResponse record, CurrentUser currentUser) {
        switch (currentUser.primaryRole()) {
            case "SCHOOL_ADMIN" -> {
            }
            case "COLLEGE_ADMIN" -> {
                Long studentDeptId = jdbcTemplate.queryForObject(
                        "SELECT dept_id FROM sys_user WHERE id = ? AND is_deleted = 0",
                        Long.class,
                        record.studentId()
                );
                if (studentDeptId == null || !studentDeptId.equals(currentUser.managedDeptId())) {
                    throw new AppException(ApiResponse.FORBIDDEN, "access denied for current data scope");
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
                        record.studentId()
                );
                if (assigned == null || assigned == 0) {
                    throw new AppException(ApiResponse.FORBIDDEN, "access denied for current data scope");
                }
            }
            default -> throw new AppException(ApiResponse.FORBIDDEN, "access denied for current data scope");
        }
    }

    private Object[] appendScopeArgs(Object[] scopeArgs, int limit, int offset) {
        Object[] result = new Object[scopeArgs.length + 2];
        System.arraycopy(scopeArgs, 0, result, 0, scopeArgs.length);
        result[scopeArgs.length] = limit;
        result[scopeArgs.length + 1] = offset;
        return result;
    }
}
