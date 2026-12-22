package com.adoud.s3.rules;

import com.adoud.s3.scanner.BucketInspectionResult;
import com.adoud.s3.scanner.BucketInspectionResult.PublicAccessBlockData;
import com.adoud.s3.scanner.ConfigResult;
import com.adoud.s3.scanner.ConfigState;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class BlockPublicAccessRule implements S3SecurityRule {

    public static final String RULE_ID = "S3-PAB-001";
    public static final String CATEGORY = "PUBLIC_ACCESS";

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
        ConfigResult<PublicAccessBlockData> res = inspection.publicAccessBlock();

        if (res.state() == ConfigState.ACCESS_DENIED || res.state() == ConfigState.ERROR
            || res.state() == ConfigState.UNSUPPORTED) {
            return RuleEvaluationResult.inconclusive(RULE_ID, CATEGORY,
                "Block Public Access could not be verified (" + res.state() + "): " + res.message());
        }

        if (res.state() == ConfigState.NOT_CONFIGURED || res.value() == null) {
            return RuleEvaluationResult.finding(
                RULE_ID, CATEGORY,
                "Bucket Block Public Access Not Configured",
                "Bucket '" + inspection.bucketName() + "' does not have a bucket-level S3 Block Public Access configuration. Note: AWS account-level Block Public Access settings and bucket policies also affect effective public exposure.",
                Severity.HIGH,
                "Defined Rule S3-PAB-001: Missing bucket-level Public Access Block configuration is rated HIGH because no bucket-level guardrail prevents accidental public ACLs or policies.",
                "getPublicAccessBlock returned NOT_CONFIGURED (" + (res.message() != null ? res.message() : "No configuration found") + ").",
                "Without Block Public Access enabled, future ACL changes or permissive bucket policies can inadvertently expose stored objects to the public internet. Effective exposure depends on both bucket-level and account-level settings.",
                "Enable all four S3 Block Public Access settings at the bucket level (and review account-level settings) unless the bucket is explicitly intended for public static content.",
                "1. Open AWS S3 Console > Buckets > " + inspection.bucketName() + " > Permissions.\n"
                    + "2. Under 'Block public access (bucket settings)', click Edit.\n"
                    + "3. Enable BlockPublicAcls, IgnorePublicAcls, BlockPublicPolicy, and RestrictPublicBuckets.\n"
                    + "4. Save changes and verify account-level Block Public Access in S3 settings.\n"
                    + "CLI: aws s3api put-public-access-block --bucket " + inspection.bucketName()
                    + " --public-access-block-configuration BlockPublicAcls=true,IgnorePublicAcls=true,BlockPublicPolicy=true,RestrictPublicBuckets=true",
                "Click 'Verify Fix' in ADOUD after updating the configuration. ADOUD will call GetPublicAccessBlock again and resolve this finding only when all four flags return true."
            );
        }

        PublicAccessBlockData pab = res.value();
        if (pab.allBlocked()) {
            return RuleEvaluationResult.passed(RULE_ID, CATEGORY,
                "All four bucket-level Block Public Access settings are enabled.");
        }

        List<String> disabled = new ArrayList<>();
        if (!pab.blockPublicAcls()) disabled.add("BlockPublicAcls");
        if (!pab.ignorePublicAcls()) disabled.add("IgnorePublicAcls");
        if (!pab.blockPublicPolicy()) disabled.add("BlockPublicPolicy");
        if (!pab.restrictPublicBuckets()) disabled.add("RestrictPublicBuckets");

        Severity severity = pab.noneBlocked() ? Severity.HIGH : Severity.MEDIUM;
        String basis = pab.noneBlocked()
            ? "Defined Rule S3-PAB-001: All four Block Public Access flags are disabled, rated HIGH."
            : "Defined Rule S3-PAB-001: Partial Block Public Access configuration (" + disabled.size() + " of 4 flags disabled), rated MEDIUM.";

        return RuleEvaluationResult.finding(
            RULE_ID, CATEGORY,
            pab.noneBlocked() ? "Block Public Access Completely Disabled" : "Block Public Access Partially Disabled",
            "Bucket '" + inspection.bucketName() + "' has disabled Block Public Access flag(s): " + String.join(", ", disabled)
                + ". Account-level Block Public Access settings and bucket policies should also be checked for effective exposure.",
            severity,
            basis,
            "BlockPublicAcls=" + pab.blockPublicAcls()
                + ", IgnorePublicAcls=" + pab.ignorePublicAcls()
                + ", BlockPublicPolicy=" + pab.blockPublicPolicy()
                + ", RestrictPublicBuckets=" + pab.restrictPublicBuckets(),
            "Disabled Block Public Access flags weaken the safety net protecting this bucket from accidental public ACLs or public bucket policies.",
            "Enable the remaining Block Public Access settings to protect the bucket against unintended public access.",
            "1. Open AWS S3 Console > Buckets > " + inspection.bucketName() + " > Permissions.\n"
                + "2. Click Edit under 'Block public access (bucket settings)'.\n"
                + "3. Check: " + String.join(", ", disabled) + ".\n"
                + "4. Confirm and save changes.\n"
                + "CLI: aws s3api put-public-access-block --bucket " + inspection.bucketName()
                + " --public-access-block-configuration BlockPublicAcls=true,IgnorePublicAcls=true,BlockPublicPolicy=true,RestrictPublicBuckets=true",
            "Click 'Verify Fix' in ADOUD. ADOUD will re-query GetPublicAccessBlock and resolve this finding once all four settings are enabled."
        );
    }
}
