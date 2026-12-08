package cn.wfit.internship.material.dto;

import java.time.LocalDateTime;

public record SubmissionVersionResponse(
        Long id,
        Long submissionId,
        Integer versionNo,
        String contentJson,
        String fileSnapshotJson,
        Long submitterId,
        String submitterRole,
        String status,
        LocalDateTime submittedAt
) {
}
