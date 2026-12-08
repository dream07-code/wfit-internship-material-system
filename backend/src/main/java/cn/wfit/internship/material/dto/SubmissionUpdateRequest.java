package cn.wfit.internship.material.dto;

import java.util.List;

public record SubmissionUpdateRequest(
        String contentJson,
        List<Long> attachmentFileIds
) {
}
