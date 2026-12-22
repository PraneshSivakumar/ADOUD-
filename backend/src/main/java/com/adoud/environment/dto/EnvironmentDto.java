package com.adoud.environment.dto;

import java.time.Instant;

public record EnvironmentDto(
    String environmentId,
    String environmentName,
    String environmentType,
    String awsAccountId,
    String awsRegion,
    String endpointUrl,
    String connectionStatus,
    String lastError,
    boolean active,
    Instant lastVerifiedAt
) {}
