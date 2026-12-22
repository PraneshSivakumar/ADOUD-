package com.adoud.controller;

import com.adoud.dto.ApiResponse;
import com.adoud.dto.LoginRequestDto;
import com.adoud.entity.AuditLog;
import com.adoud.entity.CloudConnection;
import com.adoud.repository.AuditLogRepository;
import com.adoud.repository.CloudConnectionRepository;
import com.adoud.s3.scanner.DynamicS3ClientManager;
import com.adoud.s3.scanner.DynamicS3ClientManager.SessionInfo;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import software.amazon.awssdk.services.s3.model.ListBucketsResponse;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final DynamicS3ClientManager clientManager;
    private final CloudConnectionRepository connectionRepository;
    private final AuditLogRepository auditLogRepository;

    public AuthController(
        DynamicS3ClientManager clientManager,
        CloudConnectionRepository connectionRepository,
        AuditLogRepository auditLogRepository
    ) {
        this.clientManager = clientManager;
        this.connectionRepository = connectionRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @GetMapping("/session")
    public ApiResponse<Map<String, Object>> getSession() {
        SessionInfo info = clientManager.getSessionInfo();
        CloudConnection conn = connectionRepository.findByName("default-s3").orElse(null);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("authenticated", info.authenticated());
        payload.put("mode", info.mode());
        payload.put("region", info.region());
        payload.put("endpointUrl", info.endpointUrl());
        payload.put("maskedAccessKeyId", info.maskedAccessKeyId());
        payload.put("dataSource", info.dataSourceLabel());
        payload.put("connectionStatus", conn != null ? conn.getStatus() : "NOT_TESTED");
        payload.put("lastError", conn != null ? conn.getLastError() : null);
        return ApiResponse.ok(payload);
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<Map<String, Object>>> login(@Valid @RequestBody LoginRequestDto req) {
        String mode = req.mode().trim().toLowerCase();
        boolean verifyLive = req.verifyConnection() == null || req.verifyConnection();

        SessionInfo info;
        if ("aws".equals(mode)) {
            if (req.accessKeyId() == null || req.accessKeyId().isBlank()
                || req.secretAccessKey() == null || req.secretAccessKey().isBlank()) {
                return ResponseEntity.badRequest().body(ApiResponse.error(
                    "MISSING_AWS_CREDENTIALS",
                    "AWS Access Key ID and Secret Access Key are required to sign in with an AWS account."
                ));
            }
            info = clientManager.switchToAws(req.accessKeyId(), req.secretAccessKey(), req.sessionToken(), req.region());
        } else if ("localstack".equals(mode)) {
            // If user does not have a LocalStack ID, DynamicS3ClientManager defaults to test/test automatically
            info = clientManager.switchToLocalStack(req.endpointUrl(), req.accessKeyId(), req.secretAccessKey(), req.region());
        } else {
            return ResponseEntity.badRequest().body(ApiResponse.error(
                "INVALID_MODE", "Supported login modes are 'aws' and 'localstack'."
            ));
        }

        CloudConnection conn = connectionRepository.findByName("default-s3").orElseGet(() -> {
            CloudConnection c = new CloudConnection();
            c.setName("default-s3");
            c.setProvider("AWS");
            return c;
        });
        conn.setMode(info.mode());
        conn.setRegion(info.region());
        conn.setEndpointUrl(info.endpointUrl());
        conn.setCredentialSource("LOGIN_SESSION (" + info.maskedAccessKeyId() + ")");
        conn.setLastVerifiedAt(Instant.now());

        Integer bucketCount = null;
        if (verifyLive) {
            try {
                ListBucketsResponse resp = clientManager.getClient().listBuckets();
                bucketCount = resp.buckets() != null ? resp.buckets().size() : 0;
                conn.setStatus("CONNECTED");
                conn.setLastError(null);
                connectionRepository.save(conn);
                auditLogRepository.save(new AuditLog(info.maskedAccessKeyId(), "AUTH_LOGIN", "S3", info.mode(),
                    "SUCCESS", "Authenticated and verified S3 connectivity (" + bucketCount + " buckets)."));
            } catch (Exception ex) {
                String err = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
                conn.setStatus("DISCONNECTED");
                conn.setLastError(err);
                connectionRepository.save(conn);
                auditLogRepository.save(new AuditLog(info.maskedAccessKeyId(), "AUTH_LOGIN", "S3", info.mode(),
                    "FAILURE", err));
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(ApiResponse.error(
                    "CONNECTION_VERIFICATION_FAILED",
                    "Credentials saved for prototype session, but S3 endpoint verification failed: " + err
                ));
            }
        } else {
            conn.setStatus("NOT_TESTED");
            conn.setLastError(null);
            connectionRepository.save(conn);
            auditLogRepository.save(new AuditLog(info.maskedAccessKeyId(), "AUTH_LOGIN_OFFLINE", "S3", info.mode(),
                "SUCCESS", "Prototype session initialized without live S3 verification."));
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("authenticated", true);
        result.put("mode", info.mode());
        result.put("region", info.region());
        result.put("endpointUrl", info.endpointUrl());
        result.put("maskedAccessKeyId", info.maskedAccessKeyId());
        result.put("dataSource", info.dataSourceLabel());
        result.put("connectionStatus", conn.getStatus());
        result.put("bucketCount", bucketCount);

        return ResponseEntity.ok(ApiResponse.ok("Signed in to ADOUD (" + info.dataSourceLabel() + ")", result));
    }

    @PostMapping("/logout")
    public ApiResponse<Map<String, Object>> logout() {
        SessionInfo prev = clientManager.getSessionInfo();
        clientManager.markLoggedOut();
        auditLogRepository.save(new AuditLog(
            prev.maskedAccessKeyId() != null ? prev.maskedAccessKeyId() : "user",
            "AUTH_LOGOUT", "S3", prev.mode(), "SUCCESS", "User signed out of cloud session."
        ));
        return ApiResponse.ok("Signed out.", Map.of("authenticated", false));
    }
}
