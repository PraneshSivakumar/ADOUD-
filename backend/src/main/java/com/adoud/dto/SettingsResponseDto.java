package com.adoud.dto;

import java.time.Instant;

public record SettingsResponseDto(
    String s3Mode,
    String dataSource,
    boolean demoMode,
    String region,
    String endpointUrl,
    String credentialSource,
    String connectionStatus,
    Instant lastVerifiedAt,
    String lastError,
    int timeoutSeconds,
    String activeProfile
) {}
