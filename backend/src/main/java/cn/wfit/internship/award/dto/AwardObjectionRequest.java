package cn.wfit.internship.award.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AwardObjectionRequest(
        @NotBlank @Size(max = 2000) String objection,
        @Size(max = 2000) String objectionResult
) {
}