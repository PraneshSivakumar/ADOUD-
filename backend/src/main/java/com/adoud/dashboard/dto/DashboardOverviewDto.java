package com.adoud.dashboard.dto;

import java.time.Instant;
import java.util.List;

public record DashboardOverviewDto(
    Long totalCloudResources,
    Long totalS3Buckets,
    Long totalEc2Instances,
    Long totalIamIdentities,
    long totalSecurityFindings,
    long openSecurityFindings,
    long criticalFindings,
    long highFindings,
    long mediumFindings,
    long lowFindings,
    long informationalFindings,
    long resolvedFindings,
    Instant latestScanTime,
    String dataSource,
    boolean demoMode,
    List<ModuleCount> findingsByModule,
    List<ModuleCount> resourceDistribution
) {
    public record ModuleCount(String moduleName, long count) {}
}
