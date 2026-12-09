package cn.wfit.internship.award.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AwardApplicationRequest(
        @NotBlank @Size(max = 32) String awardType,
        @NotNull Long applicantId,
        @NotNull Long batchId,
        @NotBlank String reason,
        String supportFileJson,
        @Size(max = 2000) String teacherComment
) {
}