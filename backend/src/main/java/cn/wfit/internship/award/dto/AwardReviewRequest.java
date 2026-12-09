package cn.wfit.internship.award.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AwardReviewRequest(
        @NotBlank @Size(max = 16) String decision,
        Integer rank,
        @Size(max = 2000) String comment
) {
}