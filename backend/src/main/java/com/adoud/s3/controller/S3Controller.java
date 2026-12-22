package com.adoud.s3.controller;

import com.adoud.dto.ApiResponse;
import com.adoud.dto.PageResponse;
import com.adoud.s3.dto.*;
import com.adoud.s3.service.S3AuditService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/s3")
public class S3Controller {

    private final S3AuditService s3AuditService;

    public S3Controller(S3AuditService s3AuditService) {
        this.s3AuditService = s3AuditService;
    }

    @GetMapping("/overview")
    public ApiResponse<S3OverviewDto> getOverview() {
        return ApiResponse.ok(s3AuditService.getOverview());
    }

    @GetMapping("/buckets")
    public ApiResponse<PageResponse<S3BucketSummaryDto>> listBuckets(
        @RequestParam(required = false) String search,
        @RequestParam(required = false) String securityStatus,
        @RequestParam(required = false) String encryptionStatus,
        @RequestParam(required = false) String versioningStatus,
        @RequestParam(required = false) String loggingStatus,
        @RequestParam(defaultValue = "bucketName") String sortBy,
        @RequestParam(defaultValue = "asc") String sortDir,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(s3AuditService.listBuckets(
            search, securityStatus, encryptionStatus, versioningStatus, loggingStatus,
            sortBy, sortDir, page, size
        ));
    }

    @GetMapping("/buckets/{bucketName}")
    public ApiResponse<S3BucketDetailDto> getBucketDetail(@PathVariable String bucketName) {
        return ApiResponse.ok(s3AuditService.getBucketDetail(bucketName));
    }

    @GetMapping("/buckets/{bucketName}/security")
    public ApiResponse<S3BucketDetailDto> getBucketSecurity(@PathVariable String bucketName) {
        return ApiResponse.ok(s3AuditService.getBucketDetail(bucketName));
    }

    @PostMapping("/scan")
    public ApiResponse<S3ScanHistoryDto> scanAll() {
        S3ScanHistoryDto result = s3AuditService.scanAllBuckets();
        return ApiResponse.ok("S3 full scan completed with status: " + result.status(), result);
    }

    @PostMapping("/scan/{bucketName}")
    public ApiResponse<S3ScanHistoryDto> scanBucket(@PathVariable String bucketName) {
        S3ScanHistoryDto result = s3AuditService.scanSingleBucket(bucketName);
        return ApiResponse.ok("Scan completed for bucket '" + bucketName + "'", result);
    }

    @GetMapping("/findings")
    public ApiResponse<PageResponse<S3FindingDto>> listFindings(
        @RequestParam(required = false) String bucketName,
        @RequestParam(required = false) String severity,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) String checkCategory,
        @RequestParam(required = false) String search,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(s3AuditService.listFindings(bucketName, severity, status, checkCategory, search, page, size));
    }

    @GetMapping("/findings/{findingId}")
    public ApiResponse<S3FindingDto> getFinding(@PathVariable Long findingId) {
        return ApiResponse.ok(s3AuditService.getFindingById(findingId));
    }

    @PostMapping("/findings/{findingId}/verify")
    public ApiResponse<VerifyFixResponseDto> verifyFix(@PathVariable Long findingId) {
        VerifyFixResponseDto result = s3AuditService.verifyFix(findingId);
        return ApiResponse.ok(result.reason(), result);
    }

    @GetMapping("/scans")
    public ApiResponse<PageResponse<S3ScanHistoryDto>> listScans(
        @RequestParam(required = false) String bucketName,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ApiResponse.ok(s3AuditService.listScans(bucketName, page, size));
    }

    /**
     * Strictly DEMO-ONLY endpoint (HTTP 403 in localstack/aws mode).
     * Never modifies real AWS or LocalStack resources.
     */
    @PostMapping("/demo/simulate-fix/{findingId}")
    public ApiResponse<String> simulateDemoFix(@PathVariable Long findingId) {
        String msg = s3AuditService.simulateDemoRemediation(findingId);
        return ApiResponse.ok(msg, msg);
    }
}
