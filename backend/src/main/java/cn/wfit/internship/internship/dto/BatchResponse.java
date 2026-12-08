package cn.wfit.internship.internship.dto;

import java.time.LocalDateTime;

public record BatchResponse(
        Long id,
        String batchCode,
        String batchName,
        String academicYear,
        String semester,
        LocalDateTime openAt,
        LocalDateTime closeAt,
        Boolean allowLateSubmission,
        String status,
        Long deptId,
        String deptName,
        String ruleConfig
) {
}
