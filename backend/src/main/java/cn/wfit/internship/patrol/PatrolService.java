package cn.wfit.internship.patrol;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.patrol.dto.PatrolRequest;
import cn.wfit.internship.patrol.dto.PatrolResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class PatrolService {

    private static final List<String> METHODS = List.of("ONSITE", "ONLINE", "PHONE");

    private final JdbcTemplate jdbcTemplate;

    public PatrolService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public PatrolResponse create(PatrolRequest request, CurrentUser currentUser) {
        if (currentUser == null || !"TEACHER".equals(currentUser.primaryRole())) {
            throw new AppException(ApiResponse.FORBIDDEN, "only teachers can record patrols");
        }
        Integer batchCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM intern_batch WHERE id = ? AND is_deleted = 0",
                Integer.class,
                request.batchId()
        );
        if (batchCount == null || batchCount == 0) {
            throw new AppException(ApiResponse.NOT_FOUND, "batch not found");
        }
        String method = request.patrolMethod().toUpperCase(Locale.ROOT);
        if (!METHODS.contains(method)) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "invalid patrol method");
        }
        if (request.studentId() != null) {
            Integer assigned = jdbcTemplate.queryForObject(
                    """
                    SELECT COUNT(*) FROM intern_teacher_student
                    WHERE teacher_id = ? AND student_id = ? AND batch_id = ? AND is_deleted = 0
                    """,
                    Integer.class,
                    currentUser.id(),
                    request.studentId(),
                    request.batchId()
            );
            if (assigned == null || assigned == 0) {
                throw new AppException(ApiResponse.FORBIDDEN, "student is not assigned to current teacher");
            }
        }
        if (request.photoFileId() != null) {
            Integer owner = jdbcTemplate.queryForObject(
                    "SELECT uploader_id FROM material_file WHERE id = ? AND is_deleted = 0",
                    Integer.class,
                    request.photoFileId()
            );
            if (owner == null || !currentUser.id().equals(owner.longValue())) {
                throw new AppException(ApiResponse.FORBIDDEN, "photo must be uploaded by current teacher");
            }
        }
        jdbcTemplate.update(
                """
                INSERT INTO patrol_record
                    (teacher_id, student_id, batch_id, patrol_at, patrol_method, patrol_place,
                     student_performance, photo_file_id, status,
                     create_time, update_time, created_by, updated_by, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'SUBMITTED',
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, ?, ?, 0, 0)
                """,
                currentUser.id(),
                request.studentId(),
                request.batchId(),
                request.patrolAt(),
                method,
                request.patrolPlace(),
                request.studentPerformance(),
                request.photoFileId(),
                currentUser.id(),
                currentUser.id()
        );
        Long id = jdbcTemplate.queryForObject(
                "SELECT MAX(id) FROM patrol_record WHERE teacher_id = ? AND is_deleted = 0",
                Long.class,
                currentUser.id()
        );
        return find(id, currentUser);
    }

    public PageResponse<PatrolResponse> list(int page, int pageSize, CurrentUser currentUser) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 200);
        String scope;
        Object[] args;
        if ("TEACHER".equals(currentUser.primaryRole())) {
            scope = " AND p.teacher_id = ?";
            args = new Object[]{currentUser.id()};
        } else if ("COLLEGE_ADMIN".equals(currentUser.primaryRole())) {
            scope = " AND u.dept_id = ?";
            args = new Object[]{currentUser.managedDeptId()};
        } else if ("SCHOOL_ADMIN".equals(currentUser.primaryRole())) {
            scope = "";
            args = new Object[]{};
        } else {
            scope = " AND 1 = 0";
            args = new Object[]{};
        }
        Long total = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM patrol_record p
                LEFT JOIN sys_user u ON u.id = p.teacher_id AND u.is_deleted = 0
                WHERE p.is_deleted = 0
                """ + scope,
                Long.class,
                args
        );
        List<PatrolResponse> items = jdbcTemplate.query(
                selectSql() + scope + """
                        ORDER BY p.patrol_at DESC, p.id DESC
                        LIMIT ? OFFSET ?
                        """,
                (rs, rowNum) -> map(rs),
                concat(args, new Object[]{safeSize, (safePage - 1) * safeSize})
        );
        return PageResponse.of(items, total == null ? 0 : total, safePage, safeSize);
    }

    public PatrolResponse find(Long id, CurrentUser currentUser) {
        List<PatrolResponse> rows = jdbcTemplate.query(
                selectSql() + " AND p.id = ?",
                (rs, rowNum) -> map(rs),
                id
        );
        if (rows.isEmpty()) {
            throw new AppException(ApiResponse.NOT_FOUND, "patrol record not found");
        }
        PatrolResponse record = rows.get(0);
        if ("TEACHER".equals(currentUser.primaryRole())
                && !currentUser.id().equals(record.teacherId())) {
            throw new AppException(ApiResponse.FORBIDDEN, "access denied for current data scope");
        }
        if ("COLLEGE_ADMIN".equals(currentUser.primaryRole())) {
            Long teacherDeptId = jdbcTemplate.queryForObject(
                    "SELECT dept_id FROM sys_user WHERE id = ? AND is_deleted = 0",
                    Long.class,
                    record.teacherId()
            );
            if (teacherDeptId == null || !teacherDeptId.equals(currentUser.managedDeptId())) {
                throw new AppException(ApiResponse.FORBIDDEN, "access denied for current data scope");
            }
        }
        return record;
    }

    private String selectSql() {
        return """
                SELECT p.id, p.teacher_id, tu.real_name AS teacher_name,
                       p.student_id, su.real_name AS student_name,
                       p.batch_id, b.batch_code, p.patrol_at, p.patrol_method,
                       p.patrol_place, p.student_performance, p.photo_file_id, p.status
                FROM patrol_record p
                LEFT JOIN sys_user tu ON tu.id = p.teacher_id AND tu.is_deleted = 0
                LEFT JOIN sys_user su ON su.id = p.student_id AND su.is_deleted = 0
                LEFT JOIN intern_batch b ON b.id = p.batch_id AND b.is_deleted = 0
                WHERE p.is_deleted = 0
                """;
    }

    private PatrolResponse map(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new PatrolResponse(
                rs.getLong("id"),
                rs.getLong("teacher_id"),
                rs.getString("teacher_name"),
                (Long) rs.getObject("student_id"),
                rs.getString("student_name"),
                rs.getLong("batch_id"),
                rs.getString("batch_code"),
                rs.getTimestamp("patrol_at").toLocalDateTime(),
                rs.getString("patrol_method"),
                rs.getString("patrol_place"),
                rs.getString("student_performance"),
                (Long) rs.getObject("photo_file_id"),
                rs.getString("status")
        );
    }

    private Object[] concat(Object[] first, Object[] second) {
        Object[] result = new Object[first.length + second.length];
        System.arraycopy(first, 0, result, 0, first.length);
        System.arraycopy(second, 0, result, first.length, second.length);
        return result;
    }
}
