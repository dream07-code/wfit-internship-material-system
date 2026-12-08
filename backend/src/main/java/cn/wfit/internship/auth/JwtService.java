package cn.wfit.internship.auth;

import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.exception.AppException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class JwtService {

    private static final String TOKEN_TYPE_ACCESS = "access";
    private static final String TOKEN_TYPE_REFRESH = "refresh";

    private final SecretKey key;
    private final Duration accessTtl;
    private final Duration refreshTtl;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.access-ttl-minutes}") long accessTtlMinutes,
            @Value("${app.jwt.refresh-ttl-days}") long refreshTtlDays
    ) {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.jwt.secret must contain at least 32 bytes");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTtl = Duration.ofMinutes(accessTtlMinutes);
        this.refreshTtl = Duration.ofDays(refreshTtlDays);
    }

    public String generateAccessToken(CurrentUser user) {
        return generateToken(user, TOKEN_TYPE_ACCESS, accessTtl);
    }

    public String generateRefreshToken(CurrentUser user) {
        return generateToken(user, TOKEN_TYPE_REFRESH, refreshTtl);
    }

    public CurrentUser parseAccessToken(String token) {
        return parse(token, TOKEN_TYPE_ACCESS);
    }

    public CurrentUser parseRefreshToken(String token) {
        return parse(token, TOKEN_TYPE_REFRESH);
    }

    public long getAccessTtlSeconds() {
        return accessTtl.toSeconds();
    }

    private String generateToken(CurrentUser user, String tokenType, Duration ttl) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(String.valueOf(user.id()))
                .claim("username", user.username())
                .claim("role", user.primaryRole())
                .claim("deptId", user.deptId())
                .claim("managedDeptId", user.managedDeptId())
                .claim("permissions", String.join(",", user.permissions()))
                .claim("type", tokenType)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(key)
                .compact();
    }

    private CurrentUser parse(String token, String expectedType) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            if (!expectedType.equals(claims.get("type", String.class))) {
                throw new AppException(ApiResponse.UNAUTHORIZED, "invalid token type");
            }

            Set<String> permissions = Arrays.stream(
                            claims.get("permissions", String.class).split(","))
                    .filter(permission -> !permission.isBlank())
                    .collect(Collectors.toCollection(HashSet::new));

            return new CurrentUser(
                    Long.valueOf(claims.getSubject()),
                    claims.get("username", String.class),
                    claims.get("role", String.class),
                    claims.get("deptId", Long.class),
                    claims.get("managedDeptId", Long.class),
                    permissions
            );
        } catch (AppException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new AppException(ApiResponse.UNAUTHORIZED, "invalid token");
        }
    }
}
