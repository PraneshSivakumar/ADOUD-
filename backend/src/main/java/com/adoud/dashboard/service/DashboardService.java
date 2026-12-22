package com.adoud.dashboard.service;

import com.adoud.dashboard.dto.*;
import com.adoud.dashboard.dto.DashboardOverviewDto.ModuleCount;
import com.adoud.dto.PageResponse;
import com.adoud.integration.dto.UnifiedFindingDto;
import com.adoud.integration.service.CentralIntegrationService;
import com.adoud.s3.dto.S3ScanHistoryDto;
import com.adoud.s3.scanner.S3BucketProvider;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;

@Service
public class DashboardService {

    private final CentralIntegrationService integrationService;
    private final S3BucketProvider bucketProvider;

    public DashboardService(
        CentralIntegrationService integrationService,
        S3BucketProvider bucketProvider
    ) {
        this.integrationService = integrationService;
        this.bucketProvider = bucketProvider;
    }

    public DashboardOverviewDto getOverview() {
        List<ServiceStatusDto> modules = integrationService.getAllModuleStatuses();
        List<UnifiedFindingDto> findings = integrationService.getAllFindings(null, null, null);

        Long s3Count = findResourceCount(modules, "s3");
        Long ec2Count = findResourceCount(modules, "ec2");
        Long iamCount = findResourceCount(modules, "iam");
        Long cwCount = findResourceCount(modules, "cloudwatch");
        Long ctCount = findResourceCount(modules, "cloudtrail");

        long totalResources = (s3Count != null ? s3Count : 0L)
            + (ec2Count != null ? ec2Count : 0L)
            + (iamCount != null ? iamCount : 0L)
            + (cwCount != null ? cwCount : 0L);

        long totalFindings = findings.size();
        long openFindings = findings.stream().filter(f -> "OPEN".equalsIgnoreCase(f.status())).count();
        long resolvedFindings = findings.stream().filter(f -> "RESOLVED".equalsIgnoreCase(f.status())).count();
        long critical = countSeverity(findings, "CRITICAL", true);
        long high = countSeverity(findings, "HIGH", true);
        long medium = countSeverity(findings, "MEDIUM", true);
        long low = countSeverity(findings, "LOW", true);
        long info = countSeverity(findings, "INFORMATIONAL", true);

        Instant latestScan = modules.stream()
            .map(ServiceStatusDto::lastScanTime)
            .filter(Objects::nonNull)
            .max(Instant::compareTo)
            .orElse(null);

        List<ModuleCount> findingsByModule = List.of(
            new ModuleCount("S3", findings.stream().filter(f -> "S3".equalsIgnoreCase(f.moduleName())).count()),
            new ModuleCount("EC2", findings.stream().filter(f -> "EC2".equalsIgnoreCase(f.moduleName())).count()),
            new ModuleCount("IAM", findings.stream().filter(f -> "IAM".equalsIgnoreCase(f.moduleName())).count()),
            new ModuleCount("CLOUDTRAIL", findings.stream().filter(f -> "CLOUDTRAIL".equalsIgnoreCase(f.moduleName())).count()),
            new ModuleCount("CLOUDWATCH", findings.stream().filter(f -> "CLOUDWATCH".equalsIgnoreCase(f.moduleName())).count())
        );

        List<ModuleCount> resourceDist = List.of(
            new ModuleCount("S3", s3Count != null ? s3Count : 0L),
            new ModuleCount("EC2", ec2Count != null ? ec2Count : 0L),
            new ModuleCount("IAM", iamCount != null ? iamCount : 0L),
            new ModuleCount("CLOUDTRAIL", ctCount != null ? ctCount : 0L),
            new ModuleCount("CLOUDWATCH", cwCount != null ? cwCount : 0L)
        );

        return new DashboardOverviewDto(
            totalResources,
            s3Count,
            ec2Count,
            iamCount,
            totalFindings,
            openFindings,
            critical,
            high,
            medium,
            low,
            info,
            resolvedFindings,
            latestScan,
            bucketProvider.getDataSourceLabel(),
            bucketProvider.isDemoMode(),
            findingsByModule,
            resourceDist
        );
    }

    public SecuritySummaryDto getSecuritySummary() {
        List<UnifiedFindingDto> findings = integrationService.getAllFindings(null, null, null);
        long total = findings.size();
        long open = findings.stream().filter(f -> "OPEN".equalsIgnoreCase(f.status())).count();
        long resolved = findings.stream().filter(f -> "RESOLVED".equalsIgnoreCase(f.status())).count();

        long critTotal = countSeverity(findings, "CRITICAL", false);
        long critOpen = countSeverity(findings, "CRITICAL", true);
        long highTotal = countSeverity(findings, "HIGH", false);
        long highOpen = countSeverity(findings, "HIGH", true);
        long medTotal = countSeverity(findings, "MEDIUM", false);
        long medOpen = countSeverity(findings, "MEDIUM", true);
        long lowTotal = countSeverity(findings, "LOW", false);
        long lowOpen = countSeverity(findings, "LOW", true);
        long infoTotal = countSeverity(findings, "INFORMATIONAL", false);
        long infoOpen = countSeverity(findings, "INFORMATIONAL", true);

        List<SecuritySummaryDto.SeverityBucket> distribution = List.of(
            new SecuritySummaryDto.SeverityBucket("CRITICAL", critTotal, critOpen),
            new SecuritySummaryDto.SeverityBucket("HIGH", highTotal, highOpen),
            new SecuritySummaryDto.SeverityBucket("MEDIUM", medTotal, medOpen),
            new SecuritySummaryDto.SeverityBucket("LOW", lowTotal, lowOpen),
            new SecuritySummaryDto.SeverityBucket("INFORMATIONAL", infoTotal, infoOpen)
        );

        return new SecuritySummaryDto(
            total, open, resolved, critTotal, highTotal, medTotal, lowTotal, infoTotal,
            distribution, bucketProvider.getDataSourceLabel(), bucketProvider.isDemoMode()
        );
    }

    public List<ServiceStatusDto> getServiceStatuses() {
        return integrationService.getAllModuleStatuses();
    }

    public List<RecentAlertDto> getRecentAlerts() {
        List<UnifiedFindingDto> findings = integrationService.getAllFindings(null, null, null);
        return findings.stream().limit(15).map(f -> new RecentAlertDto(
            f.s3NumericId() != null ? f.s3NumericId() : Math.abs((long) f.findingId().hashCode()),
            f.s3NumericId(),
            f.findingId(),
            f.moduleName(),
            f.resourceName() != null ? f.resourceName() : f.resourceId(),
            f.title(),
            f.severity(),
            f.status(),
            f.moduleName(),
            f.detectedAt(),
            f.lastUpdated()
        )).toList();
    }

    public PageResponse<S3ScanHistoryDto> getScanHistory(int page, int size) {
        List<S3ScanHistoryDto> all = integrationService.getAllScanHistory();
        int safeSize = Math.min(100, Math.max(1, size));
        int safePage = Math.max(0, page);
        int from = Math.min(all.size(), safePage * safeSize);
        int to = Math.min(all.size(), from + safeSize);
        int totalPages = (int) Math.ceil((double) all.size() / safeSize);
        return new PageResponse<>(all.subList(from, to), safePage, safeSize, all.size(), totalPages);
    }

    private Long findResourceCount(List<ServiceStatusDto> modules, String key) {
        return modules.stream()
            .filter(m -> key.equalsIgnoreCase(m.serviceKey()))
            .findFirst()
            .map(ServiceStatusDto::resourceCount)
            .orElse(null);
    }

    private long countSeverity(List<UnifiedFindingDto> findings, String sev, boolean openOnly) {
        return findings.stream()
            .filter(f -> sev.equalsIgnoreCase(f.severity()))
            .filter(f -> !openOnly || "OPEN".equalsIgnoreCase(f.status()))
            .count();
    }
}
