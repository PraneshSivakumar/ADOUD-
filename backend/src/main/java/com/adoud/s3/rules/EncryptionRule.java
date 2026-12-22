package com.adoud.s3.rules;

import com.adoud.s3.scanner.BucketInspectionResult;
import com.adoud.s3.scanner.BucketInspectionResult.EncryptionData;
import com.adoud.s3.scanner.ConfigResult;
import com.adoud.s3.scanner.ConfigState;
import org.springframework.stereotype.Component;

@Component
public class EncryptionRule implements S3SecurityRule {

    public static final String RULE_ID = "S3-ENC-001";
    public static final String CATEGORY = "ENCRYPTION";

    @Override
    public String getRuleId() {
        return RULE_ID;
    }

    @Override
    public String getCheckCategory() {
        return CATEGORY;
    }

    @Override
    public RuleEvaluationResult evaluate(BucketInspectionResult inspection) {
        ConfigResult<EncryptionData> res = inspection.encryption();

        // Critical: Do NOT claim encryption is absent if the API call failed or was denied/unsupported.
        if (res.state() == ConfigState.ACCESS_DENIED || res.state() == ConfigState.ERROR
            || res.state() == ConfigState.UNSUPPORTED) {
            return RuleEvaluationResult.inconclusive(RULE_ID, CATEGORY,
                "Default encryption could not be verified (" + res.state() + "): " + res.message());
        }

        if (res.state() == ConfigState.NOT_CONFIGURED || res.value() == null) {
            return RuleEvaluationResult.finding(
                RULE_ID, CATEGORY,
                "Default Bucket Encryption Not Configured",
                "Bucket '" + inspection.bucketName() + "' does not have a default server-side encryption configuration explicitly returned by the S3 API.",
                Severity.MEDIUM,
                "Defined Rule S3-ENC-001: Missing default server-side encryption configuration is rated MEDIUM (protecting data at rest).",
                "getBucketEncryption returned NOT_CONFIGURED (" + (res.message() != null ? res.message() : "ServerSideEncryptionConfigurationNotFoundError") + ").",
                "Without default encryption configured, objects uploaded without explicit encryption headers may be stored without verified AES-256 or KMS protection, weakening data-at-rest compliance.",
                "Configure default server-side encryption using SSE-S3 (AES256) or SSE-KMS (aws:kms) for stronger key management and auditability.",
                "1. Open AWS S3 Console > Buckets > " + inspection.bucketName() + " > Properties > Default encryption.\n"
                    + "2. Click Edit.\n"
                    + "3. Choose SSE-S3 (AES256) or SSE-KMS (aws:kms) with Bucket Key enabled.\n"
                    + "4. Save changes.\n"
                    + "CLI: aws s3api put-bucket-encryption --bucket " + inspection.bucketName()
                    + " --server-side-encryption-configuration '{\"Rules\":[{\"ApplyServerSideEncryptionByDefault\":{\"SSEAlgorithm\":\"AES256\"}}]}'",
                "Click 'Verify Fix' in ADOUD. ADOUD will invoke GetBucketEncryption and resolve this finding once a default encryption algorithm is detected."
            );
        }

        return RuleEvaluationResult.passed(RULE_ID, CATEGORY,
            "Default server-side encryption enabled (" + res.value().sseAlgorithm() + ").");
    }
}
