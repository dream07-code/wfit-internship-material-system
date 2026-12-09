package cn.wfit.internship.dispersed.dto;

import java.time.LocalDateTime;

public record DispersedLetterResponse(
        Long id,
        Long applicationId,
        String letterNo,
        String generateMode,
        Long fileId,
        String receiveStatus,
        LocalDateTime receivedAt
) {
}
