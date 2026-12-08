package cn.wfit.internship.internship.dto;

import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record BatchUpdateRequest(
        @Size(max = 128) String batchName,
        LocalDateTime openAt,
        LocalDateTime closeAt,
        Boolean allowLateSubmission,
        String status,
        Long deptId,
        String ruleConfig
) {
}
