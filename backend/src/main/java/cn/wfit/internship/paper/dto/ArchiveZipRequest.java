package cn.wfit.internship.paper.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ArchiveZipRequest(
        @NotEmpty @Size(max = 500) List<Long> submissionIds
) {
}