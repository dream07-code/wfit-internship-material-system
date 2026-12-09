package cn.wfit.internship.internship.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record InternshipCreateRequest(
        @NotBlank Long batchId,
        Long teacherId,
        @Size(max = 16) String internType,
        @Size(max = 255) String unitName,
        @Size(max = 64) String unitCreditCode,
        @Size(max = 500) String unitAddress,
        @Size(max = 128) String position,
        @Size(max = 64) String enterpriseMentor,
        @Size(max = 20) String mentorPhone,
        LocalDate startDate,
        LocalDate endDate
) {
}
