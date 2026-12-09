package cn.wfit.internship.score.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record ScoreInputRequest(
        @NotNull Long studentId,
        @NotNull Long batchId,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal processScore,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal materialScore,
        @NotNull @DecimalMin("0") @DecimalMax("100") BigDecimal defenseScore
) {
}