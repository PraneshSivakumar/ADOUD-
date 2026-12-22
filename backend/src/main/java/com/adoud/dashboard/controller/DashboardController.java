package com.adoud.dashboard.controller;

import com.adoud.dashboard.dto.*;
import com.adoud.dashboard.service.DashboardService;
import com.adoud.dto.ApiResponse;
import com.adoud.dto.PageResponse;
import com.adoud.s3.dto.S3ScanHistoryDto;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/overview")
    public ApiResponse<DashboardOverviewDto> getOverview() {
        return ApiResponse.ok(dashboardService.getOverview());
    }

    @GetMapping("/security-summary")
    public ApiResponse<SecuritySummaryDto> getSecuritySummary() {
        return ApiResponse.ok(dashboardService.getSecuritySummary());
    }

    @GetMapping("/recent-alerts")
    public ApiResponse<List<RecentAlertDto>> getRecentAlerts() {
        return ApiResponse.ok(dashboardService.getRecentAlerts());
    }

    @GetMapping("/service-status")
    public ApiResponse<List<ServiceStatusDto>> getServiceStatus() {
        return ApiResponse.ok(dashboardService.getServiceStatuses());
    }

    @GetMapping("/scan-history")
    public ApiResponse<PageResponse<S3ScanHistoryDto>> getScanHistory(
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(dashboardService.getScanHistory(page, size));
    }
}
