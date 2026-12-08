package cn.wfit.internship.system;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.system.dto.DeptCreateRequest;
import cn.wfit.internship.system.dto.DeptResponse;
import cn.wfit.internship.system.dto.DeptUpdateRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class DeptService {

    private final JdbcTemplate jdbcTemplate;

    public DeptService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public DeptResponse create(DeptCreateRequest request, CurrentUser currentUser) {
        if (request.parentId() != null && findRaw(request.parentId()) == null) {
            throw new AppException(ApiResponse.NOT_FOUND, "parent department not found");
        }

        List<Long> duplicates = jdbcTemplate.queryForList(
                """
                SELECT id FROM sys_dept
                WHERE dept_code = ? AND is_deleted = 0
                  AND ((? IS NULL AND parent_id IS NULL) OR parent_id = ?)
                """,
                Long.class,
                request.deptCode(),
                request.parentId(),
                request.parentId()
        );
        if (!duplicates.isEmpty()) {
            throw new AppException(ApiResponse.CONFLICT, "duplicate department code");
        }

        jdbcTemplate.update(
                """
                INSERT INTO sys_dept (parent_id, dept_code, dept_name, dept_type, sort_order, status,
                                      create_time, update_time, created_by, updated_by, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, 'ACTIVE',
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, ?, ?, 0, 0)
                """,
                request.parentId(),
                request.deptCode(),
                request.deptName(),
                request.deptType(),
                request.sortOrder() == null ? 0 : request.sortOrder(),
                currentUser.id(),
                currentUser.id()
        );
        Long deptId = jdbcTemplate.queryForObject(
                "SELECT id FROM sys_dept WHERE dept_code = ? AND is_deleted = 0 ORDER BY id DESC LIMIT 1",
                Long.class,
                request.deptCode()
        );
        return findResponse(deptId);
    }

    public DeptResponse update(Long deptId, DeptUpdateRequest request, CurrentUser currentUser) {
        RawDept existing = findRaw(deptId);
        if (existing == null) {
            throw new AppException(ApiResponse.NOT_FOUND, "department not found");
        }

        if (request.deptCode() != null) {
            List<Long> duplicates = jdbcTemplate.queryForList(
                    """
                    SELECT id FROM sys_dept
                    WHERE dept_code = ? AND id <> ? AND is_deleted = 0
                      AND ((? IS NULL AND parent_id IS NULL) OR parent_id = ?)
                    """,
                    Long.class,
                    request.deptCode(),
                    deptId,
                    request.parentId() == null ? existing.parentId() : request.parentId(),
                    request.parentId() == null ? existing.parentId() : request.parentId()
            );
            if (!duplicates.isEmpty()) {
                throw new AppException(ApiResponse.CONFLICT, "duplicate department code");
            }
        }

        jdbcTemplate.update(
                """
                UPDATE sys_dept
                SET parent_id = COALESCE(?, parent_id),
                    dept_code = COALESCE(?, dept_code),
                    dept_name = COALESCE(?, dept_name),
                    dept_type = COALESCE(?, dept_type),
                    sort_order = COALESCE(?, sort_order),
                    status = COALESCE(?, status),
                    update_time = CURRENT_TIMESTAMP,
                    updated_by = ?
                WHERE id = ? AND is_deleted = 0
                """,
                request.parentId(),
                request.deptCode(),
                request.deptName(),
                request.deptType(),
                request.sortOrder(),
                request.status(),
                currentUser.id(),
                deptId
        );
        return findResponse(deptId);
    }

    public List<DeptResponse> tree() {
        List<RawDept> departments = jdbcTemplate.query(
                """
                SELECT id, parent_id, dept_code, dept_name, dept_type, sort_order, status
                FROM sys_dept
                WHERE is_deleted = 0
                ORDER BY sort_order, id
                """,
                (rs, rowNum) -> new RawDept(
                        rs.getLong("id"),
                        (Long) rs.getObject("parent_id"),
                        rs.getString("dept_code"),
                        rs.getString("dept_name"),
                        rs.getString("dept_type"),
                        rs.getInt("sort_order"),
                        rs.getString("status")
                )
        );

        Map<Long, DeptResponse> nodes = new HashMap<>();
        for (RawDept department : departments) {
            nodes.put(department.id(), new DeptResponse(
                    department.id(),
                    department.parentId(),
                    department.deptCode(),
                    department.deptName(),
                    department.deptType(),
                    department.sortOrder(),
                    department.status(),
                    new ArrayList<>()
            ));
        }

        List<DeptResponse> roots = new ArrayList<>();
        for (RawDept department : departments) {
            DeptResponse node = nodes.get(department.id());
            if (department.parentId() == null) {
                roots.add(node);
            } else {
                DeptResponse parent = nodes.get(department.parentId());
                if (parent != null) {
                    parent.children().add(node);
                } else {
                    roots.add(node);
                }
            }
        }
        roots.sort(Comparator.comparing(DeptResponse::sortOrder).thenComparing(DeptResponse::id));
        return roots;
    }

    public DeptResponse findResponse(Long deptId) {
        RawDept raw = findRaw(deptId);
        if (raw == null) {
            return null;
        }
        return new DeptResponse(
                raw.id(),
                raw.parentId(),
                raw.deptCode(),
                raw.deptName(),
                raw.deptType(),
                raw.sortOrder(),
                raw.status(),
                new ArrayList<>()
        );
    }

    private RawDept findRaw(Long deptId) {
        if (deptId == null) {
            return null;
        }
        List<RawDept> departments = jdbcTemplate.query(
                """
                SELECT id, parent_id, dept_code, dept_name, dept_type, sort_order, status
                FROM sys_dept
                WHERE id = ? AND is_deleted = 0
                """,
                (rs, rowNum) -> new RawDept(
                        rs.getLong("id"),
                        (Long) rs.getObject("parent_id"),
                        rs.getString("dept_code"),
                        rs.getString("dept_name"),
                        rs.getString("dept_type"),
                        rs.getInt("sort_order"),
                        rs.getString("status")
                ),
                deptId
        );
        return departments.isEmpty() ? null : departments.get(0);
    }

    private record RawDept(
            Long id,
            Long parentId,
            String deptCode,
            String deptName,
            String deptType,
            int sortOrder,
            String status
    ) {
    }
}
