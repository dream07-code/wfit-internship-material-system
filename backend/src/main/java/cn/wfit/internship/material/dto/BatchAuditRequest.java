package cn.wfit.internship.material.dto;

import java.util.List;

public record BatchAuditRequest(List<Long> submissionIds, long expectedVersion) {
}
