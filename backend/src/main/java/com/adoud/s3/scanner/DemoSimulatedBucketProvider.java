package com.adoud.s3.scanner;

import com.adoud.s3.scanner.BucketInspectionResult.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Strictly opt-in simulated S3 provider activated ONLY when adoud.s3.mode=demo.
 * Every bucket, finding, and scan generated with this provider is permanently tagged
 * with dataSource = DEMO_SIMULATED so it can never be mistaken for live AWS data.
 */
@Component
@ConditionalOnProperty(name = "adoud.s3.mode", havingValue = "demo")
public class DemoSimulatedBucketProvider implements S3BucketProvider {

    private static final Logger log = LoggerFactory.getLogger(DemoSimulatedBucketProvider.class);

    private final Map<String, BucketInspectionResult> buckets = new ConcurrentHashMap<>();

    public DemoSimulatedBucketProvider() {
        log.warn("ADOUD started in OPT-IN DEMO_SIMULATED mode (adoud.s3.mode=demo). "
            + "Starts with 0 buckets until /api/simulation/error or LocalStack Lab creates issues.");
    }

    public void resetDemoBuckets() {
        buckets.clear();
        seedDemoBuckets();
    }

    public void clearDemoBuckets() {
        buckets.clear();
    }

    public void seedCleanBaselineBucket() {
        buckets.clear();
        Instant now = Instant.now();
        buckets.put("adoud-prod-secure-vault", new BucketInspectionResult(
            "adoud-prod-secure-vault", now.minus(10, ChronoUnit.DAYS), "DEMO_SIMULATED", ConfigResult.available("us-east-1"),
            ConfigResult.available(new PublicAccessBlockData(true, true, true, true)),
            ConfigResult.available("{\"Version\":\"2012-10-17\",\"Statement\":[{\"Sid\":\"DenyInsecureTransport\",\"Effect\":\"Deny\",\"Principal\":\"*\",\"Action\":\"s3:*\",\"Resource\":\"arn:aws:s3:::adoud-prod-secure-vault/*\",\"Condition\":{\"Bool\":{\"aws:SecureTransport\":\"false\"}}}]}"),
            ConfigResult.disabledByOwnership("BucketOwnerEnforced"),
            ConfigResult.available("BucketOwnerEnforced"),
            ConfigResult.available(new EncryptionData("AES256", null, true)),
            ConfigResult.available("Enabled"),
            ConfigResult.available(new LoggingData(true, "adoud-central-access-logs", "prod-secure-vault/"))
        ));
    }

    @Override
    public List<BucketBasicInfo> listBuckets() {
        return buckets.values().stream()
            .sorted(Comparator.comparing(BucketInspectionResult::bucketName))
            .map(b -> new BucketBasicInfo(b.bucketName(), b.creationDate()))
            .toList();
    }

    @Override
    public BucketInspectionResult inspectBucket(String bucketName, Instant creationDate) {
        BucketInspectionResult found = buckets.get(bucketName);
        if (found == null) {
            throw new IllegalArgumentException("Demo bucket not found: " + bucketName);
        }
        return found;
    }

    @Override
    public String getDataSourceLabel() {
        return "DEMO_SIMULATED";
    }

    @Override
    public boolean isDemoMode() {
        return true;
    }

    /**
     * Allows simulating a manual administrator remediation in DEMO mode ONLY,
     * so users can test the full Verify Fix workflow without LocalStack/AWS.
     */
    public boolean simulateFix(String bucketName, String checkCategory) {
        BucketInspectionResult current = buckets.get(bucketName);
        if (current == null) return false;

        ConfigResult<PublicAccessBlockData> pab = current.publicAccessBlock();
        ConfigResult<String> policy = current.bucketPolicy();
        ConfigResult<AclData> acl = current.acl();
        ConfigResult<String> ownership = current.ownershipControls();
        ConfigResult<EncryptionData> enc = current.encryption();
        ConfigResult<String> ver = current.versioning();
        ConfigResult<LoggingData> logging = current.logging();

        switch (checkCategory.toUpperCase(Locale.ROOT)) {
            case "PUBLIC_ACCESS" -> pab = ConfigResult.available(new PublicAccessBlockData(true, true, true, true));
            case "BUCKET_POLICY" -> policy = ConfigResult.notConfigured("Risky public statements removed (simulated remediation).");
            case "ACL" -> {
                ownership = ConfigResult.available("BucketOwnerEnforced");
                acl = ConfigResult.disabledByOwnership("ACLs disabled via BucketOwnerEnforced (simulated remediation).");
            }
            case "ENCRYPTION" -> enc = ConfigResult.available(new EncryptionData("AES256", null, true));
            case "VERSIONING" -> ver = ConfigResult.available("Enabled");
            case "LOGGING" -> logging = ConfigResult.available(new LoggingData(true, "adoud-central-access-logs", bucketName + "/"));
            default -> { return false; }
        }

        buckets.put(bucketName, new BucketInspectionResult(
            current.bucketName(), current.creationDate(), "DEMO_SIMULATED",
            current.region(), pab, policy, acl, ownership, enc, ver, logging
        ));
        return true;
    }

    private void seedDemoBuckets() {
        Instant now = Instant.now();

        buckets.put("adoud-central-access-logs", new BucketInspectionResult(
            "adoud-central-access-logs", now.minus(120, ChronoUnit.DAYS), "DEMO_SIMULATED",
            ConfigResult.available("us-east-1"),
            ConfigResult.available(new PublicAccessBlockData(true, true, true, true)),
            ConfigResult.available("{\"Version\":\"2012-10-17\",\"Statement\":[{\"Sid\":\"EnforceTLSOnly\",\"Effect\":\"Deny\",\"Principal\":\"*\",\"Action\":\"s3:*\",\"Resource\":[\"arn:aws:s3:::adoud-central-access-logs\",\"arn:aws:s3:::adoud-central-access-logs/*\"],\"Condition\":{\"Bool\":{\"aws:SecureTransport\":\"false\"}}}]}"),
            ConfigResult.available(new AclData("demo-owner-01", "adoud-demo", List.of(
                new AclGrantData("CanonicalUser", null, "demo-owner-01", "adoud-demo", "FULL_CONTROL"),
                new AclGrantData("Group", "http://acs.amazonaws.com/groups/s3/LogDelivery", null, null, "WRITE")
            ))),
            ConfigResult.available("BucketOwnerPreferred"),
            ConfigResult.available(new EncryptionData("AES256", null, true)),
            ConfigResult.available("Enabled"),
            ConfigResult.available(new LoggingData(true, "adoud-central-access-logs", "self-audit/"))
        ));

        buckets.put("adoud-prod-secure-vault", new BucketInspectionResult(
            "adoud-prod-secure-vault", now.minus(90, ChronoUnit.DAYS), "DEMO_SIMULATED",
            ConfigResult.available("us-east-1"),
            ConfigResult.available(new PublicAccessBlockData(true, true, true, true)),
            ConfigResult.available("{\"Version\":\"2012-10-17\",\"Statement\":[{\"Sid\":\"DenyInsecureTransport\",\"Effect\":\"Deny\",\"Principal\":\"*\",\"Action\":\"s3:*\",\"Resource\":[\"arn:aws:s3:::adoud-prod-secure-vault/*\"],\"Condition\":{\"Bool\":{\"aws:SecureTransport\":\"false\"}}}]}"),
            ConfigResult.disabledByOwnership("ACLs are disabled because Object Ownership is set to BucketOwnerEnforced (recommended)."),
            ConfigResult.available("BucketOwnerEnforced"),
            ConfigResult.available(new EncryptionData("aws:kms", "arn:aws:kms:us-east-1:000000000000:key/demo-vault-key", true)),
            ConfigResult.available("Enabled"),
            ConfigResult.available(new LoggingData(true, "adoud-central-access-logs", "prod-secure-vault/"))
        ));

        buckets.put("adoud-public-assets-risk", new BucketInspectionResult(
            "adoud-public-assets-risk", now.minus(45, ChronoUnit.DAYS), "DEMO_SIMULATED",
            ConfigResult.available("us-east-1"),
            ConfigResult.available(new PublicAccessBlockData(false, false, false, false)),
            ConfigResult.available("{\"Version\":\"2012-10-17\",\"Statement\":[{\"Sid\":\"PublicReadGetObject\",\"Effect\":\"Allow\",\"Principal\":\"*\",\"Action\":\"s3:GetObject\",\"Resource\":\"arn:aws:s3:::adoud-public-assets-risk/*\"}]}"),
            ConfigResult.available(new AclData("demo-owner-01", "adoud-demo", List.of(
                new AclGrantData("CanonicalUser", null, "demo-owner-01", "adoud-demo", "FULL_CONTROL")
            ))),
            ConfigResult.available("ObjectWriter"),
            ConfigResult.notConfigured("Default server-side encryption is not configured."),
            ConfigResult.notConfigured("Versioning has never been configured on this bucket."),
            ConfigResult.notConfigured("Server access logging is not enabled.")
        ));

        buckets.put("adoud-legacy-uploads", new BucketInspectionResult(
            "adoud-legacy-uploads", now.minus(210, ChronoUnit.DAYS), "DEMO_SIMULATED",
            ConfigResult.available("us-west-2"),
            ConfigResult.notConfigured("No bucket-level Public Access Block configuration is set."),
            ConfigResult.notConfigured("No bucket policy is attached."),
            ConfigResult.available(new AclData("demo-owner-01", "adoud-demo", List.of(
                new AclGrantData("CanonicalUser", null, "demo-owner-01", "adoud-demo", "FULL_CONTROL"),
                new AclGrantData("Group", "http://acs.amazonaws.com/groups/global/AllUsers", null, null, "READ")
            ))),
            ConfigResult.available("ObjectWriter"),
            ConfigResult.available(new EncryptionData("AES256", null, false)),
            ConfigResult.available("Suspended"),
            ConfigResult.notConfigured("Server access logging is not enabled.")
        ));

        buckets.put("adoud-analytics-staging", new BucketInspectionResult(
            "adoud-analytics-staging", now.minus(30, ChronoUnit.DAYS), "DEMO_SIMULATED",
            ConfigResult.available("ap-south-1"),
            ConfigResult.available(new PublicAccessBlockData(true, true, false, true)),
            ConfigResult.available("{\"Version\":\"2012-10-17\",\"Statement\":[{\"Sid\":\"BroadAdminAccess\",\"Effect\":\"Allow\",\"Principal\":{\"AWS\":\"arn:aws:iam::123456789012:root\"},\"Action\":\"s3:*\",\"Resource\":[\"arn:aws:s3:::adoud-analytics-staging\",\"arn:aws:s3:::adoud-analytics-staging/*\"]}]}"),
            ConfigResult.available(new AclData("demo-owner-01", "adoud-demo", List.of(
                new AclGrantData("CanonicalUser", null, "demo-owner-01", "adoud-demo", "FULL_CONTROL")
            ))),
            ConfigResult.available("BucketOwnerPreferred"),
            ConfigResult.available(new EncryptionData("AES256", null, true)),
            ConfigResult.available("Enabled"),
            ConfigResult.notConfigured("Server access logging is not enabled.")
        ));

        buckets.put("adoud-backup-archive", new BucketInspectionResult(
            "adoud-backup-archive", now.minus(180, ChronoUnit.DAYS), "DEMO_SIMULATED",
            ConfigResult.available("eu-west-1"),
            ConfigResult.available(new PublicAccessBlockData(true, true, true, true)),
            ConfigResult.available("{\"Version\":\"2012-10-17\",\"Statement\":[{\"Sid\":\"PublicWriteExposed\",\"Effect\":\"Allow\",\"Principal\":\"*\",\"Action\":[\"s3:PutObject\",\"s3:GetObject\"],\"Resource\":\"arn:aws:s3:::adoud-backup-archive/*\"}]}"),
            ConfigResult.disabledByOwnership("ACLs are disabled because Object Ownership is set to BucketOwnerEnforced (recommended)."),
            ConfigResult.available("BucketOwnerEnforced"),
            ConfigResult.notConfigured("Default server-side encryption is not configured."),
            ConfigResult.available("Enabled"),
            ConfigResult.available(new LoggingData(true, "adoud-central-access-logs", "backup-archive/"))
        ));
    }
}
