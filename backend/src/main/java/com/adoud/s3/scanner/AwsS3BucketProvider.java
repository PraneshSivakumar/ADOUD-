package com.adoud.s3.scanner;

import com.adoud.config.AdoudS3Properties;
import com.adoud.s3.scanner.BucketInspectionResult.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Inspects real AWS or LocalStack S3 buckets using AWS SDK v2.
 * Distinguishes carefully between NOT_CONFIGURED, ACCESS_DENIED, UNSUPPORTED, and ERROR
 * so API failures never produce false "missing encryption/policy/logging" findings.
 */
@Component
@ConditionalOnExpression("!'demo'.equalsIgnoreCase('${adoud.s3.mode:localstack}')")
public class AwsS3BucketProvider implements S3BucketProvider {

    private static final Logger log = LoggerFactory.getLogger(AwsS3BucketProvider.class);

    private final DynamicS3ClientManager clientManager;
    private final AdoudS3Properties properties;

    public AwsS3BucketProvider(DynamicS3ClientManager clientManager, AdoudS3Properties properties) {
        this.clientManager = clientManager;
        this.properties = properties;
    }

    @Override
    public List<BucketBasicInfo> listBuckets() {
        ListBucketsResponse response = clientManager.getClient().listBuckets();
        if (response.buckets() == null) {
            return List.of();
        }
        return response.buckets().stream()
            .map(b -> new BucketBasicInfo(b.name(), b.creationDate()))
            .toList();
    }

    @Override
    public BucketInspectionResult inspectBucket(String bucketName, Instant creationDate) {
        ConfigResult<String> region = fetchRegion(bucketName);
        ConfigResult<PublicAccessBlockData> pab = fetchPublicAccessBlock(bucketName);
        ConfigResult<String> policy = fetchBucketPolicy(bucketName);
        ConfigResult<String> ownership = fetchOwnershipControls(bucketName);
        ConfigResult<AclData> acl = fetchAcl(bucketName, ownership);
        ConfigResult<EncryptionData> encryption = fetchEncryption(bucketName);
        ConfigResult<String> versioning = fetchVersioning(bucketName);
        ConfigResult<LoggingData> logging = fetchLogging(bucketName);

        return new BucketInspectionResult(
            bucketName,
            creationDate,
            getDataSourceLabel(),
            region,
            pab,
            policy,
            acl,
            ownership,
            encryption,
            versioning,
            logging
        );
    }

    @Override
    public String getDataSourceLabel() {
        return clientManager.getSessionInfo().dataSourceLabel();
    }

    @Override
    public boolean isDemoMode() {
        return false;
    }

    private ConfigResult<String> fetchRegion(String bucketName) {
        try {
            GetBucketLocationResponse resp = clientManager.getClient().getBucketLocation(
                GetBucketLocationRequest.builder().bucket(bucketName).build());
            String loc = resp.locationConstraintAsString();
            if (loc == null || loc.isBlank() || "null".equalsIgnoreCase(loc)) {
                // AWS returns empty/null for us-east-1
                loc = "us-east-1";
            }
            return ConfigResult.available(loc);
        } catch (S3Exception ex) {
            return mapS3Exception("getBucketLocation", bucketName, ex, false);
        } catch (SdkClientException ex) {
            return ConfigResult.error("Connection failed while fetching region: " + ex.getMessage());
        }
    }

    private ConfigResult<PublicAccessBlockData> fetchPublicAccessBlock(String bucketName) {
        try {
            GetPublicAccessBlockResponse resp = clientManager.getClient().getPublicAccessBlock(
                GetPublicAccessBlockRequest.builder().bucket(bucketName).build());
            PublicAccessBlockConfiguration cfg = resp.publicAccessBlockConfiguration();
            if (cfg == null) {
                return ConfigResult.notConfigured("No bucket-level Public Access Block configuration is set.");
            }
            return ConfigResult.available(new PublicAccessBlockData(
                Boolean.TRUE.equals(cfg.blockPublicAcls()),
                Boolean.TRUE.equals(cfg.ignorePublicAcls()),
                Boolean.TRUE.equals(cfg.blockPublicPolicy()),
                Boolean.TRUE.equals(cfg.restrictPublicBuckets())
            ));
        } catch (S3Exception ex) {
            String code = errorCode(ex);
            if ("NoSuchPublicAccessBlockConfiguration".equalsIgnoreCase(code)) {
                return ConfigResult.notConfigured("No bucket-level Public Access Block configuration is set.");
            }
            return mapS3Exception("getPublicAccessBlock", bucketName, ex, false);
        } catch (SdkClientException ex) {
            return ConfigResult.error("Connection failed while fetching Public Access Block: " + ex.getMessage());
        }
    }

    private ConfigResult<String> fetchBucketPolicy(String bucketName) {
        try {
            GetBucketPolicyResponse resp = clientManager.getClient().getBucketPolicy(
                GetBucketPolicyRequest.builder().bucket(bucketName).build());
            String policy = resp.policy();
            if (policy == null || policy.isBlank()) {
                return ConfigResult.notConfigured("No bucket policy is attached.");
            }
            return ConfigResult.available(policy);
        } catch (S3Exception ex) {
            String code = errorCode(ex);
            if ("NoSuchBucketPolicy".equalsIgnoreCase(code)) {
                return ConfigResult.notConfigured("No bucket policy is attached.");
            }
            return mapS3Exception("getBucketPolicy", bucketName, ex, false);
        } catch (SdkClientException ex) {
            return ConfigResult.error("Connection failed while fetching bucket policy: " + ex.getMessage());
        }
    }

    private ConfigResult<String> fetchOwnershipControls(String bucketName) {
        try {
            GetBucketOwnershipControlsResponse resp = clientManager.getClient().getBucketOwnershipControls(
                GetBucketOwnershipControlsRequest.builder().bucket(bucketName).build());
            if (resp.ownershipControls() != null && resp.ownershipControls().rules() != null
                && !resp.ownershipControls().rules().isEmpty()) {
                String ownership = resp.ownershipControls().rules().get(0).objectOwnershipAsString();
                return ConfigResult.available(ownership);
            }
            return ConfigResult.notConfigured("No explicit ownership controls configured.");
        } catch (S3Exception ex) {
            String code = errorCode(ex);
            if ("OwnershipControlsNotFoundError".equalsIgnoreCase(code)) {
                return ConfigResult.notConfigured("No explicit ownership controls configured.");
            }
            return mapS3Exception("getBucketOwnershipControls", bucketName, ex, true);
        } catch (SdkClientException ex) {
            return ConfigResult.error("Connection failed while fetching ownership controls: " + ex.getMessage());
        }
    }

    private ConfigResult<AclData> fetchAcl(String bucketName, ConfigResult<String> ownership) {
        if (ownership.state() == ConfigState.AVAILABLE
            && "BucketOwnerEnforced".equalsIgnoreCase(ownership.value())) {
            return ConfigResult.disabledByOwnership(
                "ACLs are disabled because Object Ownership is set to BucketOwnerEnforced (recommended).");
        }
        try {
            GetBucketAclResponse resp = clientManager.getClient().getBucketAcl(
                GetBucketAclRequest.builder().bucket(bucketName).build());
            String ownerId = resp.owner() != null ? resp.owner().id() : null;
            String ownerName = resp.owner() != null ? resp.owner().displayName() : null;
            List<AclGrantData> grants = new ArrayList<>();
            if (resp.grants() != null) {
                for (Grant g : resp.grants()) {
                    Grantee gr = g.grantee();
                    grants.add(new AclGrantData(
                        gr != null ? gr.typeAsString() : "Unknown",
                        gr != null ? gr.uri() : null,
                        gr != null ? gr.id() : null,
                        gr != null ? gr.displayName() : null,
                        g.permissionAsString()
                    ));
                }
            }
            return ConfigResult.available(new AclData(ownerId, ownerName, grants));
        } catch (S3Exception ex) {
            String code = errorCode(ex);
            if ("AccessControlListNotSupported".equalsIgnoreCase(code)) {
                return ConfigResult.disabledByOwnership("ACLs are disabled for this bucket.");
            }
            return mapS3Exception("getBucketAcl", bucketName, ex, false);
        } catch (SdkClientException ex) {
            return ConfigResult.error("Connection failed while fetching ACL: " + ex.getMessage());
        }
    }

    private ConfigResult<EncryptionData> fetchEncryption(String bucketName) {
        try {
            GetBucketEncryptionResponse resp = clientManager.getClient().getBucketEncryption(
                GetBucketEncryptionRequest.builder().bucket(bucketName).build());
            ServerSideEncryptionConfiguration cfg = resp.serverSideEncryptionConfiguration();
            if (cfg == null || cfg.rules() == null || cfg.rules().isEmpty()) {
                return ConfigResult.notConfigured("No default server-side encryption rule found.");
            }
            ServerSideEncryptionRule rule = cfg.rules().get(0);
            ServerSideEncryptionByDefault def = rule.applyServerSideEncryptionByDefault();
            if (def == null || def.sseAlgorithmAsString() == null) {
                return ConfigResult.notConfigured("Default encryption rule does not specify an algorithm.");
            }
            return ConfigResult.available(new EncryptionData(
                def.sseAlgorithmAsString(),
                def.kmsMasterKeyID(),
                rule.bucketKeyEnabled()
            ));
        } catch (S3Exception ex) {
            String code = errorCode(ex);
            if ("ServerSideEncryptionConfigurationNotFoundError".equalsIgnoreCase(code)) {
                return ConfigResult.notConfigured("Default server-side encryption is not configured.");
            }
            return mapS3Exception("getBucketEncryption", bucketName, ex, false);
        } catch (SdkClientException ex) {
            return ConfigResult.error("Connection failed while fetching encryption: " + ex.getMessage());
        }
    }

    private ConfigResult<String> fetchVersioning(String bucketName) {
        try {
            GetBucketVersioningResponse resp = clientManager.getClient().getBucketVersioning(
                GetBucketVersioningRequest.builder().bucket(bucketName).build());
            String status = resp.statusAsString();
            if (status == null || status.isBlank()) {
                return ConfigResult.notConfigured("Versioning has never been configured on this bucket.");
            }
            return ConfigResult.available(status);
        } catch (S3Exception ex) {
            return mapS3Exception("getBucketVersioning", bucketName, ex, false);
        } catch (SdkClientException ex) {
            return ConfigResult.error("Connection failed while fetching versioning: " + ex.getMessage());
        }
    }

    private ConfigResult<LoggingData> fetchLogging(String bucketName) {
        try {
            GetBucketLoggingResponse resp = clientManager.getClient().getBucketLogging(
                GetBucketLoggingRequest.builder().bucket(bucketName).build());
            LoggingEnabled loggingEnabled = resp.loggingEnabled();
            if (loggingEnabled == null || loggingEnabled.targetBucket() == null || loggingEnabled.targetBucket().isBlank()) {
                return ConfigResult.notConfigured("Server access logging is not enabled.");
            }
            return ConfigResult.available(new LoggingData(
                true,
                loggingEnabled.targetBucket(),
                loggingEnabled.targetPrefix()
            ));
        } catch (S3Exception ex) {
            return mapS3Exception("getBucketLogging", bucketName, ex, false);
        } catch (SdkClientException ex) {
            return ConfigResult.error("Connection failed while fetching logging: " + ex.getMessage());
        }
    }

    private <T> ConfigResult<T> mapS3Exception(String op, String bucketName, S3Exception ex, boolean treat501AsUnsupported) {
        String code = errorCode(ex);
        String msg = ex.awsErrorDetails() != null ? ex.awsErrorDetails().errorMessage() : ex.getMessage();
        int status = ex.statusCode();
        log.debug("S3 op {} failed for bucket {} (status={}, code={}): {}", op, bucketName, status, code, msg);

        String lowerCode = code.toLowerCase(Locale.ROOT);
        if (status == 403 || lowerCode.contains("accessdenied")) {
            return ConfigResult.accessDenied("Insufficient permissions for " + op + ": " + msg);
        }
        if (status == 501 || treat501AsUnsupported && status == 400
            || lowerCode.contains("notimplemented") || lowerCode.contains("unsupported")) {
            return ConfigResult.unsupported(op + " is not supported by the current S3 endpoint/LocalStack edition.");
        }
        return ConfigResult.error(op + " failed (" + code + "): " + msg);
    }

    private String errorCode(S3Exception ex) {
        return ex.awsErrorDetails() != null && ex.awsErrorDetails().errorCode() != null
            ? ex.awsErrorDetails().errorCode() : "HTTP_" + ex.statusCode();
    }
}
