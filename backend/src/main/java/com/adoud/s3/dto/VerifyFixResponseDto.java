package com.adoud.s3.dto;

import java.time.Instant;

public record VerifyFixResponseDto(
    Long findingId,
    String findingCode,
    String bucketName,
    String ruleId,
    String previousStatus,
    String currentStatus,
    boolean verifiedResolved,
    boolean inconclusive,
    String reason,
    String latestEvidence,
    Instant verifiedAt,
    S3FindingDto finding
) {}
