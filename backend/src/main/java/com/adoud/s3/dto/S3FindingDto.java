package com.adoud.s3.dto;

import java.time.Instant;

public record S3FindingDto(
    Long id,
    String findingCode,
    String bucketName,
    String ruleId,
    String checkCategory,
    String title,
    String description,
    String severity,
    String severityRuleBasis,
    String evidence,
    String riskExplanation,
    String recommendation,
    String remediationSteps,
    String verificationGuidance,
    String status,
    String dataSource,
    Instant detectedAt,
    Instant lastVerifiedAt,
    String lastVerificationNote,
    Instant resolvedAt
) {}
