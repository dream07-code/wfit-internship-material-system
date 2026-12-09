package cn.wfit.internship.system;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.audit.OperationLogService;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.system.dto.ImportRowResult;
import cn.wfit.internship.system.dto.UserCreateRequest;
import cn.wfit.internship.system.dto.UserResponse;
import cn.wfit.internship.system.dto.UserUpdateRequest;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class UserService {

    private static final Set<String> ALLOWED_STATUSES = Set.of("ACTIVE", "DISABLED");

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;

    public UserService(JdbcTemplate jdbcTemplate, PasswordEncoder passwordEncoder) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
    }

    public UserResponse create(UserCreateRequest request, CurrentUser currentUser) {
        String username = normalizeUsername(request.username());
        if (findIdByUsername(username) != null) {
            throw new AppException(ApiResponse.CONFLICT, "duplicate username");
        }

        Long userId = insertUser(request, username);
        assignRoles(userId, normalizeRoles(request.roleCodes()));
        OperationLogService.record(jdbcTemplate, currentUser.id(), "USER_CREATE", "USER", userId, null, request);
        return findUser(userId);
    }

    public PageResponse<UserResponse> list(int page, int pageSize, String keyword, CurrentUser currentUser) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 200);
        String like = keyword == null || keyword.isBlank()
                ? null
                : "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%";

        String scopeSql;
        Object[] scopeArgs;
        if ("SCHOOL_ADMIN".equals(currentUser.primaryRole())) {
            scopeSql = "";
            scopeArgs = new Object[]{};
        } else if ("COLLEGE_ADMIN".equals(currentUser.primaryRole())) {
            scopeSql = " AND u.dept_id = ?";
            scopeArgs = new Object[]{currentUser.managedDeptId()};
        } else {
            throw new AppException(ApiResponse.FORBIDDEN, "access denied for current data scope");
        }

        Object[] countArgs = new Object[3 + scopeArgs.length];
        countArgs[0] = like;
        countArgs[1] = like;
        countArgs[2] = like;
        System.arraycopy(scopeArgs, 0, countArgs, 3, scopeArgs.length);

        Long total = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM sys_user u
                WHERE u.is_deleted = 0
                  AND (? IS NULL OR lower(u.username) LIKE ? OR lower(u.real_name) LIKE ?)
                """ + scopeSql,
                Long.class,
                countArgs
        );

        Object[] listArgs = new Object[countArgs.length + 2];
        System.arraycopy(countArgs, 0, listArgs, 0, countArgs.length);
        listArgs[countArgs.length] = safeSize;
        listArgs[countArgs.length + 1] = (safePage - 1) * safeSize;
        List<UserResponse> items = jdbcTemplate.query(
                """
                SELECT u.id, u.username, u.real_name, u.phone, u.student_no, u.employee_no,
                       u.major, u.class_name, u.dept_id, d.dept_name, u.status
                FROM sys_user u
                LEFT JOIN sys_dept d ON d.id = u.dept_id AND d.is_deleted = 0
                WHERE u.is_deleted = 0
                  AND (? IS NULL OR lower(u.username) LIKE ? OR lower(u.real_name) LIKE ?)
                """ + scopeSql + " " + """
                ORDER BY u.id
                LIMIT ? OFFSET ?
                """,
                (rs, rowNum) -> new UserResponse(
                        rs.getLong("id"),
                        rs.getString("username"),
                        rs.getString("real_name"),
                        rs.getString("phone"),
                        rs.getString("student_no"),
                        rs.getString("employee_no"),
                        rs.getString("major"),
                        rs.getString("class_name"),
                        (Long) rs.getObject("dept_id"),
                        rs.getString("dept_name"),
                        rs.getString("status"),
                        loadRoleCodes(rs.getLong("id"))
                ),
                listArgs
        );

        return PageResponse.of(items, total == null ? 0 : total, safePage, safeSize);
    }

    public UserResponse update(Long userId, UserUpdateRequest request, CurrentUser currentUser) {
        UserResponse existing = findUser(userId);
        if (existing == null) {
            throw new AppException(ApiResponse.NOT_FOUND, "user not found");
        }

        if (request.status() != null && !ALLOWED_STATUSES.contains(request.status())) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "invalid user status");
        }

        jdbcTemplate.update(
                """
                UPDATE sys_user
                SET real_name = COALESCE(?, real_name),
                    phone = COALESCE(?, phone),
                    student_no = COALESCE(?, student_no),
                    employee_no = COALESCE(?, employee_no),
                    major = COALESCE(?, major),
                    class_name = COALESCE(?, class_name),
                    dept_id = COALESCE(?, dept_id),
                    status = COALESCE(?, status),
                    update_time = CURRENT_TIMESTAMP,
                    updated_by = ?
                WHERE id = ? AND is_deleted = 0
                """,
                request.realName(),
                request.phone(),
                request.studentNo(),
                request.employeeNo(),
                request.major(),
                request.className(),
                request.deptId(),
                request.status(),
                currentUser.id(),
                userId
        );

        if (request.roleCodes() != null) {
            assignRoles(userId, normalizeRoles(request.roleCodes()));
        }
        OperationLogService.record(jdbcTemplate, currentUser.id(), "USER_UPDATE", "USER", userId, existing, request);
        return findUser(userId);
    }

    public List<ImportRowResult> importUsers(MultipartFile file, CurrentUser currentUser) {
        if (file == null || file.isEmpty()) {
            throw new AppException(ApiResponse.BAD_REQUEST, "import file is required");
        }

        String originalName = file.getOriginalFilename() == null
                ? ""
                : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        List<String[]> rows;
        try {
            if (originalName.endsWith(".csv")) {
                rows = parseCsv(file);
            } else if (originalName.endsWith(".xlsx") || originalName.endsWith(".xls")) {
                rows = parseWorkbook(file);
            } else {
                throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                        "only csv and xlsx files are supported");
            }
        } catch (IOException exception) {
            throw new AppException(ApiResponse.BAD_REQUEST, "cannot read import file", exception);
        }

        if (rows.isEmpty()) {
            return List.of();
        }

        Map<String, Integer> headers = indexHeaders(rows.get(0));
        List<ImportRowResult> results = new ArrayList<>();
        for (int index = 1; index < rows.size(); index++) {
            String[] row = rows.get(index);
            int rowNumber = index + 1;
            try {
                UserCreateRequest request = toCreateRequest(row, headers);
                UserResponse created = create(request, currentUser);
                results.add(new ImportRowResult(rowNumber, true, created.username(), "created"));
            } catch (AppException exception) {
                results.add(new ImportRowResult(rowNumber, false,
                        valueAt(row, headers, "username"), exception.getMessage()));
            } catch (RuntimeException exception) {
                results.add(new ImportRowResult(rowNumber, false,
                        valueAt(row, headers, "username"), "invalid row"));
            }
        }
        return results;
    }

    private UserCreateRequest toCreateRequest(String[] row, Map<String, Integer> headers) {
        String username = valueAt(row, headers, "username");
        String password = valueAt(row, headers, "password");
        String realName = valueAt(row, headers, "realName");
        if (username.isBlank() || password.isBlank() || realName.isBlank()) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                    "username, password and realName are required");
        }

        Long deptId = parseLong(valueAt(row, headers, "deptId"));
        String roleCodesRaw = valueAt(row, headers, "roleCodes");
        List<String> roleCodes = roleCodesRaw.isBlank()
                ? List.of("STUDENT")
                : List.of(roleCodesRaw.split("[,、;|]"));

        return new UserCreateRequest(
                username,
                password,
                realName,
                valueAt(row, headers, "phone"),
                valueAt(row, headers, "studentNo"),
                valueAt(row, headers, "employeeNo"),
                valueAt(row, headers, "major"),
                valueAt(row, headers, "className"),
                deptId,
                roleCodes
        );
    }

    private Long insertUser(UserCreateRequest request, String username) {
        String roleCodes = String.join(",", normalizeRoles(request.roleCodes()));
        jdbcTemplate.update(
                """
                INSERT INTO sys_user
                    (username, password, real_name, phone, student_no, employee_no,
                     major, class_name, dept_id, status, failed_login_attempts, locked_until,
                     create_time, update_time, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'ACTIVE', 0, NULL,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                """,
                username,
                passwordEncoder.encode(request.password()),
                request.realName(),
                blankToNull(request.phone()),
                blankToNull(request.studentNo()),
                blankToNull(request.employeeNo()),
                blankToNull(request.major()),
                blankToNull(request.className()),
                request.deptId()
        );
        Long userId = findIdByUsername(username);
        if (userId == null) {
            throw new AppException(ApiResponse.INTERNAL_ERROR, "failed to create user");
        }
        return userId;
    }

    private void assignRoles(Long userId, List<String> roleCodes) {
        jdbcTemplate.update("DELETE FROM sys_user_role WHERE user_id = ?", userId);
        for (String roleCode : roleCodes) {
            List<Long> roleIds = jdbcTemplate.queryForList(
                    "SELECT id FROM sys_role WHERE role_code = ? AND is_deleted = 0",
                    Long.class,
                    roleCode
            );
            if (roleIds.isEmpty()) {
                throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION,
                        "unknown role: " + roleCode);
            }
            jdbcTemplate.update(
                    """
                    INSERT INTO sys_user_role (user_id, role_id, create_time, update_time, is_deleted, version)
                    VALUES (?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
                    """,
                    userId,
                    roleIds.get(0)
            );
        }
    }

    private List<String> normalizeRoles(List<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return List.of("STUDENT");
        }
        Set<String> normalized = new HashSet<>();
        for (String roleCode : roleCodes) {
            if (roleCode != null && !roleCode.isBlank()) {
                normalized.add(roleCode.trim().toUpperCase(Locale.ROOT));
            }
        }
        if (normalized.isEmpty()) {
            return List.of("STUDENT");
        }
        return List.copyOf(normalized);
    }

    private UserResponse findUser(Long userId) {
        List<UserResponse> users = jdbcTemplate.query(
                """
                SELECT u.id, u.username, u.real_name, u.phone, u.student_no, u.employee_no,
                       u.major, u.class_name, u.dept_id, d.dept_name, u.status
                FROM sys_user u
                LEFT JOIN sys_dept d ON d.id = u.dept_id AND d.is_deleted = 0
                WHERE u.id = ? AND u.is_deleted = 0
                """,
                (rs, rowNum) -> new UserResponse(
                        rs.getLong("id"),
                        rs.getString("username"),
                        rs.getString("real_name"),
                        rs.getString("phone"),
                        rs.getString("student_no"),
                        rs.getString("employee_no"),
                        rs.getString("major"),
                        rs.getString("class_name"),
                        (Long) rs.getObject("dept_id"),
                        rs.getString("dept_name"),
                        rs.getString("status"),
                        loadRoleCodes(rs.getLong("id"))
                ),
                userId
        );
        return users.isEmpty() ? null : users.get(0);
    }

    private List<String> loadRoleCodes(Long userId) {
        return jdbcTemplate.queryForList(
                """
                SELECT r.role_code
                FROM sys_user_role ur
                JOIN sys_role r ON r.id = ur.role_id AND r.is_deleted = 0
                WHERE ur.user_id = ? AND ur.is_deleted = 0
                ORDER BY r.role_code
                """,
                String.class,
                userId
        );
    }

    private Long findIdByUsername(String username) {
        List<Long> ids = jdbcTemplate.queryForList(
                "SELECT id FROM sys_user WHERE username = ? AND is_deleted = 0",
                Long.class,
                username
        );
        return ids.isEmpty() ? null : ids.get(0);
    }

    private String normalizeUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "username is required");
        }
        return username.trim().toLowerCase(Locale.ROOT);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private Long parseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException exception) {
            throw new AppException(ApiResponse.BUSINESS_RULE_VIOLATION, "invalid deptId");
        }
    }

    private Map<String, Integer> indexHeaders(String[] headerRow) {
        Map<String, Integer> headers = new LinkedHashMap<>();
        for (int index = 0; index < headerRow.length; index++) {
            String header = headerRow[index].trim();
            headers.put(header, index);
            headers.putIfAbsent(normalizeHeader(header), index);
        }
        return headers;
    }

    private String normalizeHeader(String header) {
        return header.replace("_", "").replace("-", "").toLowerCase(Locale.ROOT);
    }

    private String valueAt(String[] row, Map<String, Integer> headers, String key) {
        Integer index = headers.get(key);
        if (index == null) {
            index = headers.get(normalizeHeader(key));
        }
        if (index == null || index >= row.length) {
            return "";
        }
        return row[index] == null ? "" : row[index].trim();
    }

    private List<String[]> parseCsv(MultipartFile file) throws IOException {
        List<String[]> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                rows.add(parseCsvLine(line));
            }
        }
        return rows;
    }

    private String[] parseCsvLine(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int index = 0; index < line.length(); index++) {
            char character = line.charAt(index);
            if (character == '"') {
                if (quoted && index + 1 < line.length() && line.charAt(index + 1) == '"') {
                    current.append('"');
                    index++;
                } else {
                    quoted = !quoted;
                }
            } else if (character == ',' && !quoted) {
                values.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(character);
            }
        }
        values.add(current.toString().trim());
        return values.toArray(new String[0]);
    }

    private List<String[]> parseWorkbook(MultipartFile file) throws IOException {
        List<String[]> rows = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(file.getInputStream())) {
            Sheet sheet = workbook.getSheetAt(0);
            for (Row row : sheet) {
                List<String> values = new ArrayList<>();
                for (Cell cell : row) {
                    values.add(cellValue(cell));
                }
                rows.add(values.toArray(new String[0]));
            }
        }
        return rows;
    }

    private String cellValue(Cell cell) {
        if (cell == null) {
            return "";
        }
        if (cell.getCellType() == CellType.NUMERIC) {
            double numeric = cell.getNumericCellValue();
            if (numeric == Math.floor(numeric)) {
                return String.valueOf((long) numeric);
            }
            return String.valueOf(numeric);
        }
        return cell.toString().trim();
    }
}
