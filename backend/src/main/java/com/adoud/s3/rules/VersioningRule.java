package com.adoud.s3.rules;

import com.adoud.s3.scanner.BucketInspectionResult;
import com.adoud.s3.scanner.ConfigResult;
import com.adoud.s3.scanner.ConfigState;
import org.springframework.stereotype.Component;

@Component
public class VersioningRule implements S3SecurityRule {

    public static final String RULE_ID = "S3-VER-001";
    public static final String CATEGORY = "VERSIONING";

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
        ConfigResult<String> res = inspection.versioning();

        if (res.state() == ConfigState.ACCESS_DENIED || res.state() == ConfigState.ERROR
            || res.state() == ConfigState.UNSUPPORTED) {
            return RuleEvaluationResult.inconclusive(RULE_ID, CATEGORY,
                "Bucket versioning could not be verified (" + res.state() + "): " + res.message());
        }

        if (res.state() == ConfigState.AVAILABLE && "Enabled".equalsIgnoreCase(res.value())) {
            return RuleEvaluationResult.passed(RULE_ID, CATEGORY, "Bucket versioning is Enabled.");
        }

        boolean suspended = res.state() == ConfigState.AVAILABLE && "Suspended".equalsIgnoreCase(res.value());
        String statusLabel = suspended ? "Suspended" : "Never Configured";

        return RuleEvaluationResult.finding(
            RULE_ID, CATEGORY,
            suspended ? "Bucket Versioning Is Suspended" : "Bucket Versioning Is Not Enabled",
            "Bucket '" + inspection.bucketName() + "' has versioning status '" + statusLabel + "'.",
            Severity.LOW,
            "Defined Rule S3-VER-001: Versioning Suspended or Never Configured is rated LOW as a resilience and recovery control.",
            "getBucketVersioning returned status: " + statusLabel + ".",
            "Without versioning, accidental deletions, unintended overwrites, or ransomware tampering can permanently destroy objects with no prior version available for recovery.",
            "Enable S3 Bucket Versioning (and optionally pair with lifecycle expiration rules for non-current versions to manage storage cost).",
            "1. Open AWS S3 Console > Buckets > " + inspection.bucketName() + " > Properties > Bucket Versioning.\n"
                + "2. Click Edit and select 'Enable'.\n"
                + "3. Save changes.\n"
                + "CLI: aws s3api put-bucket-versioning --bucket " + inspection.bucketName()
                + " --versioning-configuration Status=Enabled",
            "Click 'Verify Fix' in ADOUD. ADOUD will re-query GetBucketVersioning and resolve this finding when status equals 'Enabled'."
        );
    }
}
