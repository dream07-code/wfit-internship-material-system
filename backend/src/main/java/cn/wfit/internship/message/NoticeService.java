package cn.wfit.internship.message;

import cn.wfit.internship.auth.CurrentUser;
import cn.wfit.internship.common.api.ApiResponse;
import cn.wfit.internship.common.api.PageResponse;
import cn.wfit.internship.common.exception.AppException;
import cn.wfit.internship.message.dto.NoticeResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class NoticeService {

    private final JdbcTemplate jdbcTemplate;

    public NoticeService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void create(
            Long receiverId,
            String noticeType,
            String title,
            String content,
            String businessType,
            Long businessId,
            String businessUrl,
            Long actorId
    ) {
        if (receiverId == null) {
            return;
        }
        jdbcTemplate.update(
                """
                INSERT INTO sys_notice
                    (receiver_id, notice_type, title, content, business_type, business_id,
                     business_url, create_time, update_time, created_by, updated_by, is_deleted, version)
                VALUES (?, ?, ?, ?, ?, ?, ?,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, ?, ?, 0, 0)
                """,
                receiverId,
                noticeType,
                title,
                content,
                businessType,
                businessId,
                businessUrl,
                actorId,
                actorId
        );
    }

    public PageResponse<NoticeResponse> list(int page, int pageSize, CurrentUser currentUser) {
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), 200);
        Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_notice WHERE receiver_id = ? AND is_deleted = 0",
                Long.class,
                currentUser.id()
        );
        List<NoticeResponse> items = jdbcTemplate.query(
                """
                SELECT id, notice_type, title, content, business_type, business_id,
                       business_url, read_at, create_time
                FROM sys_notice
                WHERE receiver_id = ? AND is_deleted = 0
                ORDER BY create_time DESC, id DESC
                LIMIT ? OFFSET ?
                """,
                (rs, rowNum) -> new NoticeResponse(
                        rs.getLong("id"),
                        rs.getString("notice_type"),
                        rs.getString("title"),
                        rs.getString("content"),
                        rs.getString("business_type"),
                        (Long) rs.getObject("business_id"),
                        rs.getString("business_url"),
                        rs.getTimestamp("read_at") == null
                                ? null
                                : rs.getTimestamp("read_at").toLocalDateTime(),
                        rs.getTimestamp("create_time").toLocalDateTime()
                ),
                currentUser.id(),
                safeSize,
                (safePage - 1) * safeSize
        );
        return PageResponse.of(items, total == null ? 0 : total, safePage, safeSize);
    }

    public NoticeResponse markRead(Long noticeId, CurrentUser currentUser) {
        List<Long> receivers = jdbcTemplate.queryForList(
                "SELECT receiver_id FROM sys_notice WHERE id = ? AND is_deleted = 0",
                Long.class,
                noticeId
        );
        if (receivers.isEmpty()) {
            throw new AppException(ApiResponse.NOT_FOUND, "notice not found");
        }
        if (!currentUser.id().equals(receivers.get(0))) {
            throw new AppException(ApiResponse.FORBIDDEN, "access denied for current notice");
        }
        jdbcTemplate.update(
                """
                UPDATE sys_notice
                SET read_at = COALESCE(read_at, CURRENT_TIMESTAMP), update_time = CURRENT_TIMESTAMP
                WHERE id = ? AND is_deleted = 0
                """,
                noticeId
        );
        List<NoticeResponse> rows = jdbcTemplate.query(
                """
                SELECT id, notice_type, title, content, business_type, business_id,
                       business_url, read_at, create_time
                FROM sys_notice
                WHERE id = ? AND is_deleted = 0
                """,
                (rs, rowNum) -> new NoticeResponse(
                        rs.getLong("id"),
                        rs.getString("notice_type"),
                        rs.getString("title"),
                        rs.getString("content"),
                        rs.getString("business_type"),
                        (Long) rs.getObject("business_id"),
                        rs.getString("business_url"),
                        rs.getTimestamp("read_at") == null
                                ? null
                                : rs.getTimestamp("read_at").toLocalDateTime(),
                        rs.getTimestamp("create_time").toLocalDateTime()
                ),
                noticeId
        );
        return rows.get(0);
    }
}
