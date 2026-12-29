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
import java.util.concurrent.ThreadLocalRandom;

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
        ThreadLocalRandom rng = ThreadLocalRandom.current();

        // Always include 1-2 secure baseline buckets
        List<BucketInspectionResult> securePool = List.of(
            new BucketInspectionResult(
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
            ),
            new BucketInspectionResult(
                "adoud-prod-secure-vault", now.minus(90, ChronoUnit.DAYS), "DEMO_SIMULATED",
                ConfigResult.available("us-east-1"),
                ConfigResult.available(new PublicAccessBlockData(true, true, true, true)),
                ConfigResult.available("{\"Version\":\"2012-10-17\",\"Statement\":[{\"Sid\":\"DenyInsecureTransport\",\"Effect\":\"Deny\",\"Principal\":\"*\",\"Action\":\"s3:*\",\"Resource\":[\"arn:aws:s3:::adoud-prod-secure-vault/*\"],\"Condition\":{\"Bool\":{\"aws:SecureTransport\":\"false\"}}}]}"),
                ConfigResult.disabledByOwnership("ACLs are disabled because Object Ownership is set to BucketOwnerEnforced (recommended)."),
                ConfigResult.available("BucketOwnerEnforced"),
                ConfigResult.available(new EncryptionData("aws:kms", "arn:aws:kms:us-east-1:000000000000:key/demo-vault-key", true)),
                ConfigResult.available("Enabled"),
                ConfigResult.available(new LoggingData(true, "adoud-central-access-logs", "prod-secure-vault/"))
            )
        );
        int secureCount = rng.nextInt(1, securePool.size() + 1);
        for (int i = 0; i < secureCount; i++) {
            BucketInspectionResult b = securePool.get(i);
            buckets.put(b.bucketName(), b);
        }

        // Randomized risky buckets with varying misconfigurations per run
        List<String> riskyNames = new ArrayList<>(List.of(
            "adoud-public-assets-risk",
            "adoud-legacy-uploads",
            "adoud-analytics-staging",
            "adoud-backup-archive",
            "adoud-customer-exports"
        ));
        Collections.shuffle(riskyNames, rng);
        List<String> regions = List.of("us-east-1", "ap-south-1", "eu-west-1", "us-west-2");
        int riskyCount = rng.nextInt(2, riskyNames.size() + 1); // 2 to 5 risky buckets

        for (int i = 0; i < riskyCount; i++) {
            String name = riskyNames.get(i);
            String region = regions.get(rng.nextInt(regions.size()));

            boolean publicPab = rng.nextBoolean();
            boolean riskyPolicy = rng.nextBoolean();
            boolean publicAcl = !publicPab && rng.nextInt(3) == 0;
            boolean missingEnc = rng.nextBoolean();
            boolean missingVer = rng.nextBoolean();
            boolean missingLog = rng.nextBoolean();

            // Guarantee at least 1 misconfiguration on each risky bucket
            if (!publicPab && !riskyPolicy && !publicAcl && !missingEnc && !missingVer && !missingLog) {
                missingEnc = true;
                publicPab = true;
            }

            ConfigResult<PublicAccessBlockData> pab = publicPab
                ? ConfigResult.available(new PublicAccessBlockData(false, false, rng.nextBoolean(), true))
                : ConfigResult.available(new PublicAccessBlockData(true, true, true, true));

            ConfigResult<String> policy = riskyPolicy
                ? ConfigResult.available("{\"Version\":\"2012-10-17\",\"Statement\":[{\"Sid\":\"PublicReadGetObject\",\"Effect\":\"Allow\",\"Principal\":\"*\",\"Action\":\"s3:GetObject\",\"Resource\":\"arn:aws:s3:::" + name + "/*\"}]}")
                : ConfigResult.notConfigured("No bucket policy is attached.");

            ConfigResult<AclData> acl = publicAcl
                ? ConfigResult.available(new AclData("demo-owner-01", "adoud-demo", List.of(
                    new AclGrantData("CanonicalUser", null, "demo-owner-01", "adoud-demo", "FULL_CONTROL"),
                    new AclGrantData("Group", "http://acs.amazonaws.com/groups/global/AllUsers", null, null, "READ")
                )))
                : ConfigResult.available(new AclData("demo-owner-01", "adoud-demo", List.of(
                    new AclGrantData("CanonicalUser", null, "demo-owner-01", "adoud-demo", "FULL_CONTROL")
                )));

            ConfigResult<EncryptionData> enc = missingEnc
                ? ConfigResult.notConfigured("Default server-side encryption is not configured.")
                : ConfigResult.available(new EncryptionData("AES256", null, true));

            ConfigResult<String> ver = missingVer
                ? ConfigResult.available("Suspended")
                : ConfigResult.available("Enabled");

            ConfigResult<LoggingData> logCfg = missingLog
                ? ConfigResult.notConfigured("Server access logging is not enabled.")
                : ConfigResult.available(new LoggingData(true, "adoud-central-access-logs", name + "/"));

            buckets.put(name, new BucketInspectionResult(
                name, now.minus(rng.nextInt(15, 220), ChronoUnit.DAYS), "DEMO_SIMULATED",
                ConfigResult.available(region), pab, policy, acl,
                ConfigResult.available("ObjectWriter"), enc, ver, logCfg
            ));
        }
    }
}
