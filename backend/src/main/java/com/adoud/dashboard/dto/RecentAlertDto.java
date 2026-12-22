package com.adoud.dashboard.dto;

import java.time.Instant;

public record RecentAlertDto(
    Long id,
    Long s3FindingId,
    String findingCode,
    String service,
    String resourceId,
    String title,
    String severity,
    String status,
    String dataSource,
    Instant detectedAt,
    Instant lastVerifiedAt
) {}
