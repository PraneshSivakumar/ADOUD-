package com.adoud.dashboard.dto;

import java.util.List;

public record SecuritySummaryDto(
    long totalFindings,
    long openFindings,
    long resolvedFindings,
    long criticalFindings,
    long highFindings,
    long mediumFindings,
    long lowFindings,
    long informationalFindings,
    List<SeverityBucket> distribution,
    String dataSource,
    boolean demoMode
) {
    public record SeverityBucket(String severity, long count, long openCount) {}
}
