package cn.wfit.internship.material.dto;

import java.time.LocalDateTime;

public record SubmissionResponse(
        Long id,
        Long batchId,
        String batchCode,
        Long studentId,
        Long materialTypeId,
        String materialCode,
        String contentJson,
        String status,
        Integer currentVersionNo,
        String attachmentFileIds,
        LocalDateTime submittedAt,
        String ruleSnapshot
) {
}
