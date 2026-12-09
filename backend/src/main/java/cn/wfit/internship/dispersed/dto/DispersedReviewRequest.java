package cn.wfit.internship.dispersed.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DispersedReviewRequest(
        @NotBlank String decision,
        @Size(max = 2000) String comment
) {
}
