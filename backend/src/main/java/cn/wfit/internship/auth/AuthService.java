package cn.wfit.internship.auth;

import cn.wfit.internship.auth.dto.LoginRequest;
import cn.wfit.internship.auth.dto.RefreshRequest;
import cn.wfit.internship.auth.dto.LoginResponse;
import cn.wfit.internship.auth.dto.UserProfileResponse;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.exception.AppException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class AuthService {

    private static final List<String> ROLE_PRIORITY = List.of(
            "SCHOOL_ADMIN", "COLLEGE_ADMIN", "TEACHER", "STUDENT"
    );

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final int maxFailedAttempts;
    private final int lockMinutes;

    public AuthService(
            JdbcTemplate jdbcTemplate,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            @Value("${app.auth.max-failed-attempts}") int maxFailedAttempts,
            @Value("${app.auth.lock-minutes}") int lockMinutes
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.maxFailedAttempts = maxFailedAttempts;
        this.lockMinutes = lockMinutes;
    }
    public LoginResponse login(LoginRequest request) {
        UserRow user = findUser(request.username());
        if (user == null) {
            throw new AppException(ApiResponse.UNAUTHORIZED, "invalid username or password");
        }

        if (user.lockedUntil() != null && user.lockedUntil().isAfter(LocalDateTime.now())) {
            throw new AppException(ApiResponse.UNAUTHORIZED, "account is temporarily locked");
        }

        if (!passwordEncoder.matches(request.password(), user.password())) {
            int attempts = user.failedLoginAttempts() + 1;
            if (attempts >= maxFailedAttempts) {
                jdbcTemplate.update(
                        "UPDATE sys_user SET failed_login_attempts = ?, locked_until = ?, update_time = CURRENT_TIMESTAMP WHERE id = ?",
                        attempts,
                        LocalDateTime.now().plusMinutes(lockMinutes),
                        user.id()
                );
            } else {
                jdbcTemplate.update(
                        "UPDATE sys_user SET failed_login_attempts = ?, update_time = CURRENT_TIMESTAMP WHERE id = ?",
                        attempts,
                        user.id()
                );
            }
            throw new AppException(ApiResponse.UNAUTHORIZED, "invalid username or password");
        }

        jdbcTemplate.update(
                "UPDATE sys_user SET failed_login_attempts = 0, locked_until = NULL, last_login_at = CURRENT_TIMESTAMP, update_time = CURRENT_TIMESTAMP WHERE id = ?",
                user.id()
        );

        CurrentUser currentUser = loadCurrentUser(user.id());
        return new LoginResponse(
                jwtService.generateAccessToken(currentUser),
                jwtService.generateRefreshToken(currentUser),
                jwtService.getAccessTtlSeconds(),
                toProfile(currentUser, user.realName())
        );
    }

    public LoginResponse refresh(RefreshRequest request) {
        CurrentUser parsed = jwtService.parseRefreshToken(request.refreshToken());
        CurrentUser fresh = loadCurrentUser(parsed.id());
        return new LoginResponse(
                jwtService.generateAccessToken(fresh),
                jwtService.generateRefreshToken(fresh),
                jwtService.getAccessTtlSeconds(),
                toProfile(fresh, findUserById(fresh.id()).realName())
        );
    }
    public UserProfileResponse me(CurrentUser currentUser) {
        UserRow user = findUserById(currentUser.id());
        if (user == null) {
            throw new AppException(ApiResponse.UNAUTHORIZED, "user no longer exists");
        }
        CurrentUser fresh = loadCurrentUser(user.id());
        return toProfile(fresh, user.realName());
    }

    private CurrentUser loadCurrentUser(Long userId) {
        UserRow user = findUserById(userId);
        if (user == null) {
            throw new AppException(ApiResponse.UNAUTHORIZED, "invalid credentials");
        }

        List<String> roles = jdbcTemplate.queryForList(
                """
                SELECT r.role_code
                FROM sys_user_role ur
                JOIN sys_role r ON r.id = ur.role_id AND r.is_deleted = 0
                WHERE ur.user_id = ? AND ur.is_deleted = 0
                """,
                String.class,
                userId
        );

        String primaryRole = ROLE_PRIORITY.stream()
                .filter(roles::contains)
                .findFirst()
                .orElse("STUDENT");

        Set<String> permissions = new HashSet<>(jdbcTemplate.queryForList(
                """
                SELECT DISTINCT p.permission_code
                FROM sys_user_role ur
                JOIN sys_role_permission rp ON rp.role_id = ur.role_id AND rp.is_deleted = 0
                JOIN sys_permission p ON p.id = rp.permission_id AND p.is_deleted = 0
                WHERE ur.user_id = ? AND ur.is_deleted = 0
                """,
                String.class,
                userId
        ));

        Long managedDeptId = "COLLEGE_ADMIN".equals(primaryRole) ? user.deptId() : null;
        return new CurrentUser(
                user.id(),
                user.username(),
                primaryRole,
                user.deptId(),
                managedDeptId,
                permissions
        );
    }

    private UserProfileResponse toProfile(CurrentUser currentUser, String realName) {
        return new UserProfileResponse(
                currentUser.id(),
                currentUser.username(),
                realName,
                currentUser.primaryRole(),
                currentUser.deptId(),
                currentUser.managedDeptId(),
                currentUser.permissions()
        );
    }

    private UserRow findUser(String username) {
        String normalized = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        List<UserRow> users = jdbcTemplate.query(
                """
                SELECT id, username, password, real_name, dept_id, failed_login_attempts, locked_until
                FROM sys_user
                WHERE lower(username) = ? AND is_deleted = 0
                """,
                (rs, rowNum) -> new UserRow(
                        rs.getLong("id"),
                        rs.getString("username"),
                        rs.getString("password"),
                        rs.getString("real_name"),
                        (Long) rs.getObject("dept_id"),
                        rs.getInt("failed_login_attempts"),
                        rs.getTimestamp("locked_until") == null
                                ? null
                                : rs.getTimestamp("locked_until").toLocalDateTime()
                ),
                normalized
        );
        return users.isEmpty() ? null : users.get(0);
    }

    private UserRow findUserById(Long userId) {
        List<UserRow> users = jdbcTemplate.query(
                """
                SELECT id, username, password, real_name, dept_id, failed_login_attempts, locked_until
                FROM sys_user
                WHERE id = ? AND is_deleted = 0
                """,
                (rs, rowNum) -> new UserRow(
                        rs.getLong("id"),
                        rs.getString("username"),
                        rs.getString("password"),
                        rs.getString("real_name"),
                        (Long) rs.getObject("dept_id"),
                        rs.getInt("failed_login_attempts"),
                        rs.getTimestamp("locked_until") == null
                                ? null
                                : rs.getTimestamp("locked_until").toLocalDateTime()
                ),
                userId
        );
        return users.isEmpty() ? null : users.get(0);
    }

    private record UserRow(
            Long id,
            String username,
            String password,
            String realName,
            Long deptId,
            int failedLoginAttempts,
            LocalDateTime lockedUntil
    ) {
    }
}
