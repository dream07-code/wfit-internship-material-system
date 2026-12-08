package cn.wfit.internship.internship.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record BatchCreateRequest(
        @NotBlank @Size(max = 64) String batchCode,
        @NotBlank @Size(max = 128) String batchName,
        @NotBlank @Size(max = 16) String academicYear,
        @NotBlank @Size(max = 16) String semester,
        LocalDateTime openAt,
        LocalDateTime closeAt,
        Boolean allowLateSubmission,
        Long deptId,
        String ruleConfig
) {
}
