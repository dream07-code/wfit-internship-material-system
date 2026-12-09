package cn.wfit.internship.patrol.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record PatrolRequest(
        @NotNull Long batchId,
        Long studentId,
        @NotNull LocalDateTime patrolAt,
        @NotBlank String patrolMethod,
        @Size(max = 255) String patrolPlace,
        @Size(max = 4000) String studentPerformance,
        Long photoFileId
) {
}
