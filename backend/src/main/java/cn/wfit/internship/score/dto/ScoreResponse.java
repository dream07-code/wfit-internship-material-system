package cn.wfit.internship.score.dto;

import java.math.BigDecimal;

public record ScoreResponse(
        Long id,
        Long studentId,
        String studentName,
        String studentNo,
        Long batchId,
        String batchName,
        BigDecimal processScore,
        BigDecimal materialScore,
        BigDecimal defenseScore,
        BigDecimal totalScore,
        String scoreLevel,
        Long inputTeacherId,
        String collegeStatus,
        String schoolStatus,
        String publishStatus,
        String collegeComment,
        String schoolComment
) {
}