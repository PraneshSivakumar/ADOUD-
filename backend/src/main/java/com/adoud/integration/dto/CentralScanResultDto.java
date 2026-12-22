package com.adoud.integration.dto;

import java.time.Instant;
import java.util.List;

public record CentralScanResultDto(
    String overallStatus,   // COMPLETED | PARTIAL_SUCCESS | FAILED
    Instant startedAt,
    Instant completedAt,
    long durationMs,
    List<ModuleScanOutcome> moduleResults
) {
    public record ModuleScanOutcome(
        String moduleName,
        String status,      // COMPLETED | FAILED
        String message,
        long durationMs
    ) {}
}
