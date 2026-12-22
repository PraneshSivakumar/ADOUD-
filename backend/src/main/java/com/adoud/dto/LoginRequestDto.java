package com.adoud.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequestDto(
    @NotBlank(message = "Connection mode is required (aws or localstack)")
    String mode,
    String region,
    String endpointUrl,
    String accessKeyId,
    String secretAccessKey,
    String sessionToken,
    Boolean verifyConnection
) {}
