package com.adoud.dashboard.dto;

import java.time.Instant;

public record ServiceStatusDto(
    String serviceKey,
    String serviceName,
    String description,
    String status,                // CONNECTED | DEMO_SIMULATED | DISCONNECTED | NOT_TESTED | NOT_CONNECTED
    boolean implemented,
    Long resourceCount,           // null when not connected
    Long findingCount,            // null when not connected
    Long openFindingCount,        // null when not connected
    Instant lastScanTime,
    String route,
    String statusNote
) {}
