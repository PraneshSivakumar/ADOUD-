package com.adoud.integration.dto;

public record UnifiedResourceDto(
    String resourceId,
    String resourceName,
    String moduleName,
    String resourceType,
    String region,
    String status,
    String dataSource
) {}
