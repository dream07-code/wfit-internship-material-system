package cn.wfit.internship.paper.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PaperCheckRequest(
        long expectedVersion,
        @NotBlank @Size(max = 16) String checkResult,
        @Size(max = 2000) String correctionNote
) {
}