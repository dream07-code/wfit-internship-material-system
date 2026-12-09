package cn.wfit.internship.award.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record AwardPublicityRequest(
        @NotNull Long batchId,
        @NotBlank @Size(max = 32) String publicityType,
        @NotBlank @Size(max = 128) String title,
        @NotBlank String content,
        @NotNull LocalDateTime startAt,
        @NotNull LocalDateTime endAt
) {
}