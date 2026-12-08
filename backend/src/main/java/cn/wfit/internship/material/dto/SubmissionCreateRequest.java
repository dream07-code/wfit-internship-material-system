package cn.wfit.internship.material.dto;

import java.util.List;

public record SubmissionCreateRequest(
        Long batchId,
        Long materialTypeId,
        String contentJson,
        List<Long> attachmentFileIds
) {
}
