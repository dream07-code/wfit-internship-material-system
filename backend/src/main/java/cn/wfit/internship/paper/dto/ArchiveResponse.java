package cn.wfit.internship.paper.dto;

import java.time.LocalDateTime;

public record ArchiveResponse(
        Long id,
        Long batchId,
        String batchCode,
        Long studentId,
        String studentName,
        String studentNo,
        Long materialTypeId,
        String materialCode,
        Integer versionNo,
        String status,
        String archiveNo,
        LocalDateTime archivedAt
) {
}