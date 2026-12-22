package com.adoud.s3.dto;

import java.time.Instant;

public record S3BucketSummaryDto(
    Long id,
    String bucketName,
    String region,
    Instant creationDate,
    String publicAccessStatus,
    String encryptionStatus,
    String encryptionType,
    String versioningStatus,
    String loggingStatus,
    String securityStatus,
    int riskScore,
    int openFindingsCount,
    String dataSource,
    Instant lastScannedAt,
    String lastScanError
) {}
