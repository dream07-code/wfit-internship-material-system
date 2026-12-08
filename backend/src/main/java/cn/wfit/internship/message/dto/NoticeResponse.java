package cn.wfit.internship.message.dto;

import java.time.LocalDateTime;

public record NoticeResponse(
        Long id,
        String noticeType,
        String title,
        String content,
        String businessType,
        Long businessId,
        String businessUrl,
        LocalDateTime readAt,
        LocalDateTime createTime
) {
}
