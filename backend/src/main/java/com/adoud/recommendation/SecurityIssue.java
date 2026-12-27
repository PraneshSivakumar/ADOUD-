package com.adoud.recommendation;

import java.time.Instant;

/**
 * Common normalized security issue structure shared across S3, EC2, IAM, CloudTrail, and CloudWatch.
 */
public record SecurityIssue(
    String issueId,
    String moduleName,
    String resourceId,
    String issueType,
    String description,
    String severity,
    Instant detectedAt,
    String recommendation,
    String remediationSteps,
    String status
) {}
