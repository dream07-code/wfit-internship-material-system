package cn.wfit.internship.internship.dto;

import java.time.LocalDate;

public record InternshipResponse(
        Long id,
        Long studentId,
        String studentName,
        String studentNo,
        Long batchId,
        String batchName,
        Long teacherId,
        String teacherName,
        String internType,
        String unitName,
        String unitCreditCode,
        String unitAddress,
        String position,
        String enterpriseMentor,
        String mentorPhone,
        LocalDate startDate,
        LocalDate endDate,
        String scoreStatus
) {
}
