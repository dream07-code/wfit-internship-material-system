package cn.wfit.internship.award.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AwardRuleRequest(
        @NotNull Long batchId,
        @NotBlank @Size(max = 32) String awardType,
        @NotBlank String conditionJson,
        @NotBlank String quotaJson,
        Integer publicityDays,
        String status
) {
}