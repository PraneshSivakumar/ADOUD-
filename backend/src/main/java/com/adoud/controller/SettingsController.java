package com.adoud.controller;

import com.adoud.config.AdoudS3Properties;
import com.adoud.dto.ApiResponse;
import com.adoud.dto.SettingsResponseDto;
import com.adoud.entity.AuditLog;
import com.adoud.entity.CloudConnection;
import com.adoud.repository.AuditLogRepository;
import com.adoud.repository.CloudConnectionRepository;
import com.adoud.s3.scanner.S3BucketProvider;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/settings")
public class SettingsController {

    private final AdoudS3Properties s3Properties;
    private final S3BucketProvider bucketProvider;
    private final CloudConnectionRepository connectionRepository;
    private final AuditLogRepository auditLogRepository;
    private final Environment environment;

    public SettingsController(
        AdoudS3Properties s3Properties,
        S3BucketProvider bucketProvider,
        CloudConnectionRepository connectionRepository,
        AuditLogRepository auditLogRepository,
        Environment environment
    ) {
        this.s3Properties = s3Properties;
        this.bucketProvider = bucketProvider;
        this.connectionRepository = connectionRepository;
        this.auditLogRepository = auditLogRepository;
        this.environment = environment;
    }

    @GetMapping("/connection")
    public ApiResponse<SettingsResponseDto> getConnectionSettings() {
        CloudConnection conn = connectionRepository.findByName("default-s3").orElse(null);
        String credentialSource = bucketProvider.isDemoMode()
            ? "NONE_SIMULATED"
            : ("aws".equalsIgnoreCase(s3Properties.getMode())
                ? "AWS DefaultCredentialsProvider (env vars / IAM role / profile)"
                : "AWS env vars or LocalStack test credentials");

        String endpoint = bucketProvider.isDemoMode() || "aws".equalsIgnoreCase(s3Properties.getMode())
            ? null : s3Properties.getEndpointUrl();

        String status = conn != null ? conn.getStatus() : (bucketProvider.isDemoMode() ? "DEMO_READY" : "NOT_TESTED");
        String profiles = String.join(",", environment.getActiveProfiles());

        return ApiResponse.ok(new SettingsResponseDto(
            s3Properties.getMode(),
            bucketProvider.getDataSourceLabel(),
            bucketProvider.isDemoMode(),
            s3Properties.getRegion(),
            endpoint,
            credentialSource,
            status,
            conn != null ? conn.getLastVerifiedAt() : null,
            conn != null ? conn.getLastError() : null,
            s3Properties.getTimeoutSeconds(),
            profiles.isBlank() ? "default" : profiles
        ));
    }

    @PostMapping("/connection/test")
    public ApiResponse<Map<String, Object>> testConnection() {
        Instant now = Instant.now();
        CloudConnection conn = connectionRepository.findByName("default-s3").orElseGet(() -> {
            CloudConnection c = new CloudConnection();
            c.setName("default-s3");
            c.setProvider("AWS");
            return c;
        });
        conn.setMode(s3Properties.getMode());
        conn.setRegion(s3Properties.getRegion());
        conn.setEndpointUrl(bucketProvider.isDemoMode() || "aws".equalsIgnoreCase(s3Properties.getMode())
            ? null : s3Properties.getEndpointUrl());
        conn.setCredentialSource(bucketProvider.isDemoMode() ? "NONE_SIMULATED" : "DEFAULT_CHAIN_OR_ENV");
        conn.setLastVerifiedAt(now);

        try {
            int bucketCount = bucketProvider.listBuckets().size();
            conn.setStatus(bucketProvider.isDemoMode() ? "DEMO_READY" : "CONNECTED");
            conn.setLastError(null);
            connectionRepository.save(conn);
            auditLogRepository.save(new AuditLog("user", "CONNECTION_TEST", "S3", null, "SUCCESS",
                "Mode=" + s3Properties.getMode() + ", bucketsAccessible=" + bucketCount));

            return ApiResponse.ok("S3 connection test succeeded.", Map.of(
                "connected", true,
                "status", conn.getStatus(),
                "bucketCount", bucketCount,
                "dataSource", bucketProvider.getDataSourceLabel(),
                "demoMode", bucketProvider.isDemoMode(),
                "checkedAt", now
            ));
        } catch (Exception ex) {
            String msg = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
            conn.setStatus("DISCONNECTED");
            conn.setLastError(msg);
            connectionRepository.save(conn);
            auditLogRepository.save(new AuditLog("user", "CONNECTION_TEST", "S3", null, "FAILURE", msg));
            return ApiResponse.error("S3_CONNECTION_FAILED", "Connection test failed: " + msg);
        }
    }

    @GetMapping("/audit-logs")
    public ApiResponse<List<AuditLog>> getAuditLogs() {
        return ApiResponse.ok(auditLogRepository.findTop50ByOrderByCreatedAtDesc());
    }
}
