package cn.wfit.internship.patrol.dto;

import java.time.LocalDateTime;

public record PatrolResponse(
        Long id,
        Long teacherId,
        String teacherName,
        Long studentId,
        String studentName,
        Long batchId,
        String batchCode,
        LocalDateTime patrolAt,
        String patrolMethod,
        String patrolPlace,
        String studentPerformance,
        Long photoFileId,
        String status
) {
}
