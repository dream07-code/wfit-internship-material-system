package cn.wfit.internship.material.dto;

public record AuditDecisionRequest(long expectedVersion, String reason) {
}
