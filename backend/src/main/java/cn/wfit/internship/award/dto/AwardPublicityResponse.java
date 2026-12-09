package cn.wfit.internship.award.dto;

import java.time.LocalDateTime;

public record AwardPublicityResponse(
        Long id,
        Long batchId,
        String batchCode,
        String publicityType,
        String title,
        String content,
        LocalDateTime startAt,
        LocalDateTime endAt,
        String status,
        Long publishedBy
) {
}