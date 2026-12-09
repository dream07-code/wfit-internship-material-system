package cn.wfit.internship.score.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ScoreReviewRequest(
        @NotBlank @Size(max = 16) String decision,
        @Size(max = 2000) String comment
) {
}