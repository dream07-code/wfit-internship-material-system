package cn.wfit.internship.dispersed.dto;

import jakarta.validation.constraints.NotBlank;

public record DispersedLetterRequest(
        @NotBlank String generateMode
) {
}
