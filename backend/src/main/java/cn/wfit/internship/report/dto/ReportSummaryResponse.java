package cn.wfit.internship.report.dto;

import java.util.Map;

public record ReportSummaryResponse(
        long users,
        long batches,
        long materialTypes,
        long submissions,
        long archived,
        long pending,
        long returned,
        long publishedScores,
        long selectedAwards,
        Map<String, Long> statusCounts
) {
}