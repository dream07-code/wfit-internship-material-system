package cn.wfit.internship.dispersed.dto;

import java.time.LocalDateTime;

public record DispersedApplicationResponse(
        Long id,
        Long studentId,
        String studentName,
        String studentNo,
        Long batchId,
        String batchCode,
        String unitName,
        String unitCreditCode,
        String unitAddress,
        String position,
        String enterpriseMentor,
        String mentorPhone,
        Long parentConsentFileId,
        String teacherStatus,
        String collegeStatus,
        String finalStatus,
        String teacherComment,
        String collegeComment,
        Long letterId,
        String letterNo,
        String generateMode,
        String receiveStatus,
        LocalDateTime createdAt
) {
}
