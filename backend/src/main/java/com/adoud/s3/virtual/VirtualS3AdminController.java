package com.adoud.s3.virtual;

import com.adoud.dto.ApiResponse;
import com.adoud.exception.S3AuditException;
import com.adoud.s3.scanner.DynamicS3ClientManager;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Universal LocalStack Bucket & Misconfiguration Manager.
 * Strictly restricted to LOCALSTACK mode so real AWS resources are never modified.
 */
@RestController
@RequestMapping("/api/virtual-s3")
public class VirtualS3AdminController {

    private final DynamicS3ClientManager clientManager;

    public VirtualS3AdminController(DynamicS3ClientManager clientManager) {
        this.clientManager = clientManager;
    }

    private S3Client requireLocalStackClient() {
        String mode = clientManager.getSessionInfo().mode();
        if (!"localstack".equalsIgnoreCase(mode)) {
            throw new S3AuditException(
                "LOCALSTACK_ONLY",
                "Creating or modifying test buckets is only allowed in LOCALSTACK mode (never on real AWS).",
                HttpStatus.FORBIDDEN.value()
            );
        }
        S3Client client = clientManager.getClient();
        if (client == null) {
            throw new S3AuditException("S3_CLIENT_UNAVAILABLE", "LocalStack S3Client is not initialized.", 503);
        }
        return client;
    }

    @GetMapping("/buckets")
    public ApiResponse<List<String>> listLocalStackBuckets() {
        S3Client s3 = requireLocalStackClient();
        List<String> names = s3.listBuckets().buckets().stream().map(Bucket::name).toList();
        return ApiResponse.ok(names);
    }

    @PostMapping("/buckets")
    public ApiResponse<Map<String, Object>> createBucket(@RequestBody Map<String, String> body) {
        String bucketName = body.getOrDefault("bucketName", "").trim().toLowerCase(Locale.ROOT);
        if (bucketName.length() < 3 || !bucketName.matches("^[a-z0-9][a-z0-9.-]{1,61}[a-z0-9]$")) {
            throw new S3AuditException("INVALID_BUCKET_NAME", "Enter a valid lowercase S3 bucket name (3-63 chars).", 400);
        }
        S3Client s3 = requireLocalStackClient();
        s3.createBucket(CreateBucketRequest.builder().bucket(bucketName).build());
        return ApiResponse.ok("Created bucket '" + bucketName + "' in LocalStack.", Map.of("bucketName", bucketName));
    }

    @DeleteMapping("/buckets/{bucketName}")
    public ApiResponse<Map<String, Object>> deleteBucket(@PathVariable String bucketName) {
        S3Client s3 = requireLocalStackClient();
        s3.deleteBucket(DeleteBucketRequest.builder().bucket(bucketName).build());
        return ApiResponse.ok("Deleted bucket '" + bucketName + "' from LocalStack.", Map.of("bucketName", bucketName));
    }

    @PutMapping("/buckets/{bucketName}/config")
    public ApiResponse<Map<String, Object>> updateBucketConfig(
        @PathVariable String bucketName,
        @RequestBody Map<String, Object> body
    ) {
        S3Client s3 = requireLocalStackClient();
        String category = String.valueOf(body.getOrDefault("category", "")).toUpperCase(Locale.ROOT);
        boolean secure = Boolean.TRUE.equals(body.get("secure"));

        switch (category) {
            case "PUBLIC_ACCESS" -> {
                if (secure) {
                    s3.putPublicAccessBlock(PutPublicAccessBlockRequest.builder()
                        .bucket(bucketName)
                        .publicAccessBlockConfiguration(PublicAccessBlockConfiguration.builder()
                            .blockPublicAcls(true)
                            .ignorePublicAcls(true)
                            .blockPublicPolicy(true)
                            .restrictPublicBuckets(true)
                            .build())
                        .build());
                } else {
                    s3.deletePublicAccessBlock(DeletePublicAccessBlockRequest.builder().bucket(bucketName).build());
                }
            }
            case "BUCKET_POLICY" -> {
                if (secure) {
                    s3.deleteBucketPolicy(DeleteBucketPolicyRequest.builder().bucket(bucketName).build());
                } else {
                    String riskyPolicy = "{\"Version\":\"2012-10-17\",\"Statement\":[{\"Sid\":\"PublicReadRisk\",\"Effect\":\"Allow\",\"Principal\":\"*\",\"Action\":\"s3:GetObject\",\"Resource\":\"arn:aws:s3:::" + bucketName + "/*\"}]}";
                    s3.putBucketPolicy(PutBucketPolicyRequest.builder().bucket(bucketName).policy(riskyPolicy).build());
                }
            }
            case "ACL" -> s3.putBucketAcl(PutBucketAclRequest.builder()
                .bucket(bucketName)
                .acl(secure ? BucketCannedACL.PRIVATE : BucketCannedACL.PUBLIC_READ)
                .build());
            case "ENCRYPTION" -> {
                if (secure) {
                    s3.putBucketEncryption(PutBucketEncryptionRequest.builder()
                        .bucket(bucketName)
                        .serverSideEncryptionConfiguration(ServerSideEncryptionConfiguration.builder()
                            .rules(ServerSideEncryptionRule.builder()
                                .applyServerSideEncryptionByDefault(ServerSideEncryptionByDefault.builder()
                                    .sseAlgorithm(ServerSideEncryption.AES256)
                                    .build())
                                .build())
                            .build())
                        .build());
                } else {
                    s3.deleteBucketEncryption(DeleteBucketEncryptionRequest.builder().bucket(bucketName).build());
                }
            }
            case "VERSIONING" -> s3.putBucketVersioning(PutBucketVersioningRequest.builder()
                .bucket(bucketName)
                .versioningConfiguration(VersioningConfiguration.builder()
                    .status(secure ? BucketVersioningStatus.ENABLED : BucketVersioningStatus.SUSPENDED)
                    .build())
                .build());
            case "LOGGING" -> {
                if (secure) {
                    s3.putBucketLogging(PutBucketLoggingRequest.builder()
                        .bucket(bucketName)
                        .bucketLoggingStatus(BucketLoggingStatus.builder()
                            .loggingEnabled(LoggingEnabled.builder()
                                .targetBucket(bucketName)
                                .targetPrefix(bucketName + "-logs/")
                                .build())
                            .build())
                        .build());
                } else {
                    s3.putBucketLogging(PutBucketLoggingRequest.builder()
                        .bucket(bucketName)
                        .bucketLoggingStatus(BucketLoggingStatus.builder().build())
                        .build());
                }
            }
            default -> throw new S3AuditException("INVALID_CATEGORY", "Unknown category: " + category, 400);
        }

        return ApiResponse.ok(
            "Updated " + category + " on '" + bucketName + "' to " + (secure ? "SECURE" : "MISCONFIGURED") + ".",
            Map.of("bucketName", bucketName, "category", category, "secure", secure)
        );
    }
}
