package cn.wfit.internship.dispersed.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DispersedApplicationRequest(
        @NotNull Long batchId,
        @NotBlank @Size(max = 255) String unitName,
        @NotBlank @Size(max = 64) String unitCreditCode,
        @NotBlank @Size(max = 500) String unitAddress,
        @NotBlank @Size(max = 128) String position,
        @NotBlank @Size(max = 64) String enterpriseMentor,
        @NotBlank @Size(max = 20) String mentorPhone,
        @NotNull Long parentConsentFileId
) {
}
