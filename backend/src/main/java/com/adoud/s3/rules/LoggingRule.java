package com.adoud.s3.rules;

import com.adoud.s3.scanner.BucketInspectionResult;
import com.adoud.s3.scanner.BucketInspectionResult.LoggingData;
import com.adoud.s3.scanner.ConfigResult;
import com.adoud.s3.scanner.ConfigState;
import org.springframework.stereotype.Component;

@Component
public class LoggingRule implements S3SecurityRule {

    public static final String RULE_ID = "S3-LOG-001";
    public static final String CATEGORY = "LOGGING";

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
        ConfigResult<LoggingData> res = inspection.logging();

        if (res.state() == ConfigState.ACCESS_DENIED || res.state() == ConfigState.ERROR
            || res.state() == ConfigState.UNSUPPORTED) {
            return RuleEvaluationResult.inconclusive(RULE_ID, CATEGORY,
                "Server access logging could not be verified (" + res.state() + "): " + res.message());
        }

        if (res.state() == ConfigState.AVAILABLE && res.value() != null && res.value().enabled()) {
            return RuleEvaluationResult.passed(RULE_ID, CATEGORY,
                "Server access logging enabled -> " + res.value().targetBucket()
                    + (res.value().targetPrefix() != null ? "/" + res.value().targetPrefix() : ""));
        }

        return RuleEvaluationResult.finding(
            RULE_ID, CATEGORY,
            "Server Access Logging Disabled",
            "Bucket '" + inspection.bucketName() + "' does not have S3 server access logging configured.",
            Severity.LOW,
            "Defined Rule S3-LOG-001: Missing server access logging is rated LOW as an auditability and forensic visibility control.",
            "getBucketLogging returned NOT_CONFIGURED (no LoggingEnabled target bucket configured).",
            "Server access logs record detailed information about requests made to a bucket (requester, bucket name, request time, action, response status). Without logging, security investigations and anomaly detection lack object-level audit trails.",
            "Enable S3 server access logging pointing to a dedicated, access-restricted logging bucket with a unique prefix for this bucket.",
            "1. Create or select a dedicated logging destination bucket in the same region.\n"
                + "2. Open AWS S3 Console > Buckets > " + inspection.bucketName() + " > Properties > Server access logging.\n"
                + "3. Click Edit, select 'Enable', choose the target bucket and prefix (e.g., '" + inspection.bucketName() + "/').\n"
                + "4. Save changes.\n"
                + "CLI: aws s3api put-bucket-logging --bucket " + inspection.bucketName()
                + " --bucket-logging-status '{\"LoggingEnabled\":{\"TargetBucket\":\"<log-bucket>\",\"TargetPrefix\":\"" + inspection.bucketName() + "/\"}}'",
            "Click 'Verify Fix' in ADOUD. ADOUD will invoke GetBucketLogging and resolve this finding once a target logging bucket is configured."
        );
    }
}
