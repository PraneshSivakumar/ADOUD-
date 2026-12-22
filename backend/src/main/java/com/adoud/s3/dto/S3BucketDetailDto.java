package com.adoud.s3.dto;

import java.time.Instant;
import java.util.List;

public record S3BucketDetailDto(
    Long id,
    String bucketName,
    String region,
    Instant creationDate,
    String publicAccessStatus,
    String encryptionStatus,
    String encryptionType,
    String versioningStatus,
    String loggingStatus,
    String loggingTargetBucket,
    String loggingTargetPrefix,
    String securityStatus,
    int riskScore,
    Boolean blockPublicAcls,
    Boolean ignorePublicAcls,
    Boolean blockPublicPolicy,
    Boolean restrictPublicBuckets,
    String pabState,
    String policyState,
    String policyJson,
    String aclState,
    String aclSummaryJson,
    String ownershipControls,
    String dataSource,
    Instant lastScannedAt,
    String lastScanError,
    int openFindingsCount,
    List<S3FindingDto> findings,
    List<S3ScanHistoryDto> scanHistory
) {}
