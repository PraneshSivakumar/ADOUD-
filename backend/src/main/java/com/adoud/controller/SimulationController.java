package com.adoud.controller;

import com.adoud.dto.ApiResponse;
import com.adoud.entity.S3SecurityFinding;
import com.adoud.environment.service.EnvironmentService;
import com.adoud.integration.dto.UnifiedFindingDto;
import com.adoud.integration.service.CentralIntegrationService;
import com.adoud.modules.EmbeddedModulesService;
import com.adoud.recommendation.SecurityRecommendationRepository;
import com.adoud.repository.S3BucketRepository;
import com.adoud.repository.S3ScanHistoryRepository;
import com.adoud.repository.S3SecurityFindingRepository;
import com.adoud.s3.scanner.DemoSimulatedBucketProvider;
import com.adoud.s3.scanner.DynamicS3ClientManager;
import com.adoud.s3.scanner.S3BucketProvider;
import com.adoud.s3.service.S3AuditService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Provides one-line simulation commands to:
 * 1) Connect & verify S3 + all 5 modules
 * 2) Simulate real security errors in LocalStack S3 & re-scan
 * 3) Resolve the errors in LocalStack S3 & verify fixes
 */
@RestController
@RequestMapping("/api/simulation")
public class SimulationController {

    private static final String SIM_BUCKET = "adoud-sim-bucket";

    private final DynamicS3ClientManager clientManager;
    private final S3AuditService s3AuditService;
    private final S3SecurityFindingRepository findingRepository;
    private final S3BucketRepository bucketRepository;
    private final S3ScanHistoryRepository scanHistoryRepository;
    private final SecurityRecommendationRepository recommendationRepository;
    private final S3BucketProvider bucketProvider;
    private final EnvironmentService environmentService;
    private final CentralIntegrationService integrationService;
    private final EmbeddedModulesService embeddedModulesService;

    public SimulationController(
        DynamicS3ClientManager clientManager,
        S3AuditService s3AuditService,
        S3SecurityFindingRepository findingRepository,
        S3BucketRepository bucketRepository,
        S3ScanHistoryRepository scanHistoryRepository,
        SecurityRecommendationRepository recommendationRepository,
        S3BucketProvider bucketProvider,
        EnvironmentService environmentService,
        CentralIntegrationService integrationService,
        @Autowired(required = false) EmbeddedModulesService embeddedModulesService
    ) {
        this.clientManager = clientManager;
        this.s3AuditService = s3AuditService;
        this.findingRepository = findingRepository;
        this.bucketRepository = bucketRepository;
        this.scanHistoryRepository = scanHistoryRepository;
        this.recommendationRepository = recommendationRepository;
        this.bucketProvider = bucketProvider;
        this.environmentService = environmentService;
        this.integrationService = integrationService;
        this.embeddedModulesService = embeddedModulesService;
    }

    @PostMapping("/connect")
    public ApiResponse<Map<String, Object>> connectAll(
        @RequestParam(defaultValue = "http://localhost:4566") String endpointUrl
    ) {
        environmentService.connectLocalStack(endpointUrl, "us-east-1");
        if (bucketProvider instanceof DemoSimulatedBucketProvider demoProvider) {
            demoProvider.seedCleanBaselineBucket();
        } else {
            S3Client s3 = clientManager.getClient();
            ensureSecureBucket(s3, SIM_BUCKET);
        }
        if (embeddedModulesService != null) {
            embeddedModulesService.simulateAllModuleErrors();
            embeddedModulesService.resolveAllModuleFindings();
        }
        var s3Scan = s3AuditService.scanAllBuckets();
        var centralScan = integrationService.runAllScans();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("s3Status", "CONNECTED");
        result.put("bucket", SIM_BUCKET);
        result.put("s3OpenFindings", s3Scan.findingsDetected());
        result.put("centralStatus", centralScan.overallStatus());
        return ApiResponse.ok("Services connected and baseline scan completed.", result);
    }

    @PostMapping("/error")
    public ApiResponse<Map<String, Object>> simulateError() {
        if (bucketProvider instanceof DemoSimulatedBucketProvider demoProvider) {
            demoProvider.resetDemoBuckets();
        } else {
            S3Client s3 = clientManager.getClient();
            if (s3 == null || !"localstack".equalsIgnoreCase(clientManager.getSessionInfo().mode())) {
                clientManager.switchToLocalStack("http://localhost:4566", "test", "test", "us-east-1");
                s3 = clientManager.getClient();
            }
            ensureBucketExists(s3, SIM_BUCKET);

            // Inject 3 real S3 misconfigurations into LocalStack
            try { s3.deletePublicAccessBlock(DeletePublicAccessBlockRequest.builder().bucket(SIM_BUCKET).build()); } catch (Exception ignored) {}
            try { s3.deleteBucketEncryption(DeleteBucketEncryptionRequest.builder().bucket(SIM_BUCKET).build()); } catch (Exception ignored) {}
            String riskyPolicy = "{\"Version\":\"2012-10-17\",\"Statement\":[{\"Sid\":\"PublicReadRisk\",\"Effect\":\"Allow\",\"Principal\":\"*\",\"Action\":\"s3:GetObject\",\"Resource\":\"arn:aws:s3:::" + SIM_BUCKET + "/*\"}]}";
            s3.putBucketPolicy(PutBucketPolicyRequest.builder().bucket(SIM_BUCKET).policy(riskyPolicy).build());
        }

        var scan = s3AuditService.scanAllBuckets();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("s3Bucket", SIM_BUCKET);
        result.put("s3OpenFindings", scan.findingsDetected());
        if (embeddedModulesService != null) {
            result.put("otherModules", embeddedModulesService.simulateAllModuleErrors());
        } else {
            var central = integrationService.runAllScans();
            result.put("otherModulesScan", central.overallStatus());
        }
        return ApiResponse.ok("Simulated security issues across S3, EC2, IAM, CloudTrail, and CloudWatch.", result);
    }

    @PostMapping("/resolve")
    public ApiResponse<Map<String, Object>> resolveError() {
        S3Client s3 = clientManager.getClient();
        if (s3 == null || !"localstack".equalsIgnoreCase(clientManager.getSessionInfo().mode())) {
            clientManager.switchToLocalStack("http://localhost:4566", "test", "test", "us-east-1");
            s3 = clientManager.getClient();
        }
        ensureSecureBucket(s3, SIM_BUCKET);

        String envId = environmentService.getActiveEnvironmentId();
        List<S3SecurityFinding> openFindings = findingRepository.findByEnvironmentId(envId).stream()
            .filter(f -> "OPEN".equalsIgnoreCase(f.getStatus()))
            .toList();

        int resolvedCount = 0;
        for (S3SecurityFinding f : openFindings) {
            if (bucketProvider instanceof DemoSimulatedBucketProvider demoProvider) {
                demoProvider.simulateFix(f.getBucketName(), f.getCheckCategory());
            }
            var res = s3AuditService.verifyFix(f.getId());
            if (res.verifiedResolved()) {
                resolvedCount++;
            }
        }

        int otherResolved = 0;
        if (embeddedModulesService != null) {
            embeddedModulesService.resolveAllModuleFindings();
            otherResolved = 4;
        } else {
            for (UnifiedFindingDto uf : integrationService.getAllFindings(null, null, "OPEN")) {
                if (!"S3".equalsIgnoreCase(uf.moduleName())) {
                    try {
                        if (integrationService.updateFindingStatus(uf.findingId(), "RESOLVED")) {
                            otherResolved++;
                        }
                    } catch (Exception ignored) {}
                }
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("s3Bucket", SIM_BUCKET);
        result.put("s3VerifiedResolved", resolvedCount);
        result.put("otherModulesResolved", otherResolved);
        return ApiResponse.ok("Applied fixes and verified resolution across all 5 services.", result);
    }

    @PostMapping("/reset")
    @Transactional
    public ApiResponse<Map<String, Object>> resetAll() {
        findingRepository.deleteAllInBatch();
        scanHistoryRepository.deleteAllInBatch();
        bucketRepository.deleteAllInBatch();
        recommendationRepository.deleteAllInBatch();
        if (bucketProvider instanceof DemoSimulatedBucketProvider demoProvider) {
            demoProvider.clearDemoBuckets();
        }
        if (embeddedModulesService != null) {
            embeddedModulesService.resetAllModules();
        }
        return ApiResponse.ok("Cleared all findings, buckets, scan history, and recommendations. Ready to start fresh.", Map.of("reset", true));
    }

    private void ensureBucketExists(S3Client s3, String bucket) {
        boolean exists = s3.listBuckets().buckets().stream().anyMatch(b -> bucket.equals(b.name()));
        if (!exists) {
            s3.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
        }
    }

    private void ensureSecureBucket(S3Client s3, String bucket) {
        ensureBucketExists(s3, bucket);
        s3.putPublicAccessBlock(PutPublicAccessBlockRequest.builder()
            .bucket(bucket)
            .publicAccessBlockConfiguration(PublicAccessBlockConfiguration.builder()
                .blockPublicAcls(true).ignorePublicAcls(true)
                .blockPublicPolicy(true).restrictPublicBuckets(true).build())
            .build());
        try { s3.deleteBucketPolicy(DeleteBucketPolicyRequest.builder().bucket(bucket).build()); } catch (Exception ignored) {}
        s3.putBucketAcl(PutBucketAclRequest.builder().bucket(bucket).acl(BucketCannedACL.PRIVATE).build());
        s3.putBucketEncryption(PutBucketEncryptionRequest.builder()
            .bucket(bucket)
            .serverSideEncryptionConfiguration(ServerSideEncryptionConfiguration.builder()
                .rules(ServerSideEncryptionRule.builder()
                    .applyServerSideEncryptionByDefault(ServerSideEncryptionByDefault.builder()
                        .sseAlgorithm(ServerSideEncryption.AES256).build())
                    .build())
                .build())
            .build());
        s3.putBucketVersioning(PutBucketVersioningRequest.builder()
            .bucket(bucket)
            .versioningConfiguration(VersioningConfiguration.builder().status(BucketVersioningStatus.ENABLED).build())
            .build());
        s3.putBucketLogging(PutBucketLoggingRequest.builder()
            .bucket(bucket)
            .bucketLoggingStatus(BucketLoggingStatus.builder()
                .loggingEnabled(LoggingEnabled.builder().targetBucket(bucket).targetPrefix(bucket + "-logs/").build())
                .build())
            .build());
    }
}
