package cn.wfit.internship.award.dto;

public record AwardApplicationResponse(
        Long id,
        String awardType,
        Long applicantId,
        String applicantName,
        Long batchId,
        String batchCode,
        String reason,
        String supportFileJson,
        String teacherComment,
        Integer collegeRank,
        String collegeStatus,
        String schoolStatus,
        String publicityStatus,
        String finalStatus,
        String objection,
        String objectionResult
) {
}