package com.adoud.s3.dto;

import java.time.Instant;

public record S3ScanHistoryDto(
    Long id,
    String scanCode,
    String service,
    String scanType,
    String targetBucket,
    String status,
    String dataSource,
    int bucketsScanned,
    int findingsDetected,
    int newFindingsCount,
    int resolvedFindingsCount,
    Instant startedAt,
    Instant completedAt,
    Long durationMs,
    String errorMessage
) {}
