package com.adoud.integration.dto;

import java.time.Instant;

public record UnifiedFindingDto(
    String findingId,
    String moduleName,      // S3 | EC2 | IAM | CLOUDTRAIL | CLOUDWATCH
    String resourceId,
    String resourceName,
    String title,
    String description,
    String severity,        // CRITICAL | HIGH | MEDIUM | LOW | INFORMATIONAL
    String status,          // OPEN | RESOLVED | IGNORED
    String recommendation,
    String remediationSteps,
    Instant detectedAt,
    Instant lastUpdated,
    Long s3NumericId        // populated for S3 findings to link to Verify Fix
) {}
