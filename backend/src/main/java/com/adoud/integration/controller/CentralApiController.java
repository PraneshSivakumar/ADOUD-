package com.adoud.integration.controller;

import com.adoud.dashboard.dto.ServiceStatusDto;
import com.adoud.dto.ApiResponse;
import com.adoud.exception.ResourceNotFoundException;
import com.adoud.integration.dto.CentralScanResultDto;
import com.adoud.integration.dto.UnifiedFindingDto;
import com.adoud.integration.dto.UnifiedResourceDto;
import com.adoud.integration.service.CentralIntegrationService;
import com.adoud.recommendation.RecommendationService;
import com.adoud.recommendation.SecurityRecommendation;
import com.adoud.s3.dto.S3ScanHistoryDto;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CentralApiController {

    private final CentralIntegrationService integrationService;
    private final RecommendationService recommendationService;

    public CentralApiController(
        CentralIntegrationService integrationService,
        RecommendationService recommendationService
    ) {
        this.integrationService = integrationService;
        this.recommendationService = recommendationService;
    }

    @GetMapping("/modules/status")
    public ApiResponse<List<ServiceStatusDto>> getModulesStatus() {
        return ApiResponse.ok(integrationService.getAllModuleStatuses());
    }

    @GetMapping("/resources")
    public ApiResponse<List<UnifiedResourceDto>> getAllResources() {
        return ApiResponse.ok(integrationService.getAllResources());
    }

    @GetMapping("/findings")
    public ApiResponse<List<UnifiedFindingDto>> getAllFindings(
        @RequestParam(required = false) String module,
        @RequestParam(required = false) String severity,
        @RequestParam(required = false) String status
    ) {
        return ApiResponse.ok(integrationService.getAllFindings(module, severity, status));
    }

    @GetMapping("/findings/{id}")
    public ApiResponse<UnifiedFindingDto> getFinding(@PathVariable String id) {
        return integrationService.getAllFindings(null, null, null).stream()
            .filter(f -> f.findingId().equalsIgnoreCase(id))
            .findFirst()
            .map(ApiResponse::ok)
            .orElseThrow(() -> new ResourceNotFoundException("Finding '" + id + "' not found."));
    }

    @PutMapping("/findings/{id}/status")
    public ApiResponse<Map<String, Object>> updateFindingStatus(
        @PathVariable String id,
        @RequestBody Map<String, String> body
    ) {
        String status = body.getOrDefault("status", "RESOLVED");
        boolean updated = integrationService.updateFindingStatus(id, status);
        if (!updated) {
            throw new ResourceNotFoundException("Finding '" + id + "' could not be updated.");
        }
        return ApiResponse.ok("Finding status updated.", Map.of("findingId", id, "status", status));
    }

    @PostMapping("/findings/{id}/verify")
    public ApiResponse<Map<String, Object>> verifyFinding(@PathVariable String id) {
        return ApiResponse.ok(integrationService.verifyFinding(id));
    }

    @GetMapping("/scans/history")
    public ApiResponse<List<S3ScanHistoryDto>> getCentralScanHistory() {
        return ApiResponse.ok(integrationService.getAllScanHistory());
    }

    @PostMapping("/scans/all")
    public ApiResponse<CentralScanResultDto> runAllScans() {
        CentralScanResultDto result = integrationService.runAllScans();
        return ApiResponse.ok("All-module scan finished: " + result.overallStatus(), result);
    }

    @PostMapping("/scans/{module}")
    public ApiResponse<CentralScanResultDto> runModuleScan(@PathVariable String module) {
        CentralScanResultDto result = integrationService.runModuleScan(module);
        return ApiResponse.ok(module.toUpperCase() + " scan finished: " + result.overallStatus(), result);
    }

    @GetMapping("/recommendations")
    public ApiResponse<List<SecurityRecommendation>> getRecommendations(
        @RequestParam(required = false) String module,
        @RequestParam(required = false) String severity,
        @RequestParam(required = false) String status
    ) {
        recommendationService.syncFromFindings(integrationService.getAllFindings(null, null, null));
        return ApiResponse.ok(recommendationService.listRecommendations(module, severity, status));
    }

    @PutMapping("/recommendations/{id}/status")
    public ApiResponse<SecurityRecommendation> updateRecommendationStatus(
        @PathVariable Long id,
        @RequestBody Map<String, String> body
    ) {
        String status = body.getOrDefault("status", "IN_PROGRESS");
        SecurityRecommendation updated = recommendationService.updateStatus(id, status)
            .orElseThrow(() -> new ResourceNotFoundException("Recommendation '" + id + "' not found."));
        return ApiResponse.ok("Recommendation status updated.", updated);
    }
}
