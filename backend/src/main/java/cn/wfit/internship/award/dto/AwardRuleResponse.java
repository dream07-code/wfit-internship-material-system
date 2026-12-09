package cn.wfit.internship.award.dto;

public record AwardRuleResponse(
        Long id,
        Long batchId,
        String batchCode,
        String awardType,
        String conditionJson,
        String quotaJson,
        Integer publicityDays,
        String status
) {
}