package cn.wfit.internship.material.dto;

public record AuditQueueResponse(
        Long submissionId,
        Long batchId,
        String batchCode,
        Long studentId,
        String studentName,
        String studentNo,
        Long materialTypeId,
        String materialCode,
        String contentJson,
        String status,
        Integer expectedVersion,
        String submittedAt
) {
}
