package com.adoud.s3.dto;

import java.time.Instant;

public record S3OverviewDto(
    long totalBuckets,
    long secureBuckets,
    long potentiallyPublicBuckets,
    long encryptionIssues,
    long versioningDisabled,
    long loggingDisabled,
    long openFindings,
    long resolvedFindings,
    Instant latestScanTime,
    String dataSource,
    boolean demoMode,
    String connectionStatus,
    String connectionMessage
) {}
