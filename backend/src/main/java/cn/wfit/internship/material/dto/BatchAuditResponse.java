package cn.wfit.internship.material.dto;

import java.util.List;

public record BatchAuditResponse(List<Long> approvedIds, List<BatchAuditFailure> failures) {
}
