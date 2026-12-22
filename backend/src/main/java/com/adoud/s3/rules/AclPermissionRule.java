package com.adoud.s3.rules;

import com.adoud.s3.scanner.BucketInspectionResult;
import com.adoud.s3.scanner.BucketInspectionResult.AclData;
import com.adoud.s3.scanner.BucketInspectionResult.AclGrantData;
import com.adoud.s3.scanner.ConfigResult;
import com.adoud.s3.scanner.ConfigState;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Component
public class AclPermissionRule implements S3SecurityRule {

    public static final String RULE_ID = "S3-ACL-001";
    public static final String CATEGORY = "ACL";

    private static final String ALL_USERS_URI = "http://acs.amazonaws.com/groups/global/AllUsers";
    private static final String AUTH_USERS_URI = "http://acs.amazonaws.com/groups/global/AuthenticatedUsers";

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
        ConfigResult<AclData> res = inspection.acl();

        if (res.state() == ConfigState.DISABLED_BY_OWNERSHIP) {
            return RuleEvaluationResult.passed(RULE_ID, CATEGORY,
                "ACLs are disabled via BucketOwnerEnforced object ownership (best practice).");
        }

        if (res.state() == ConfigState.ACCESS_DENIED || res.state() == ConfigState.ERROR
            || res.state() == ConfigState.UNSUPPORTED) {
            return RuleEvaluationResult.inconclusive(RULE_ID, CATEGORY,
                "Bucket ACL could not be verified (" + res.state() + "): " + res.message());
        }

        if (res.value() == null || res.value().grants() == null) {
            return RuleEvaluationResult.passed(RULE_ID, CATEGORY, "No ACL grants reported.");
        }

        List<String> riskyEvidence = new ArrayList<>();
        Severity highest = null;

        for (AclGrantData grant : res.value().grants()) {
            String uri = grant.granteeUri();
            String perm = grant.permission() != null ? grant.permission().toUpperCase(Locale.ROOT) : "UNKNOWN";
            if (uri == null) continue;

            boolean isWriteOrFull = perm.contains("WRITE") || perm.contains("FULL_CONTROL");
            if (ALL_USERS_URI.equalsIgnoreCase(uri)) {
                Severity s = isWriteOrFull ? Severity.CRITICAL : Severity.HIGH;
                highest = maxSeverity(highest, s);
                riskyEvidence.add("Grantee AllUsers (public internet) has ACL permission '" + perm + "'");
            } else if (AUTH_USERS_URI.equalsIgnoreCase(uri)) {
                Severity s = isWriteOrFull ? Severity.HIGH : Severity.MEDIUM;
                highest = maxSeverity(highest, s);
                riskyEvidence.add("Grantee AuthenticatedUsers (any AWS account) has ACL permission '" + perm + "'");
            }
            // Note: s3/LogDelivery group is intentionally NOT flagged because it is required for S3 server access logs.
        }

        if (riskyEvidence.isEmpty()) {
            return RuleEvaluationResult.passed(RULE_ID, CATEGORY,
                "No public or AuthenticatedUsers ACL grants detected (LogDelivery group grants are permitted).");
        }

        return RuleEvaluationResult.finding(
            RULE_ID, CATEGORY,
            "Public or Broad ACL Grant Detected",
            "Bucket '" + inspection.bucketName() + "' has ACL grants exposing access to global groups (AllUsers or AuthenticatedUsers).",
            highest,
            "Defined Rule S3-ACL-001: AllUsers WRITE/FULL_CONTROL = CRITICAL; AllUsers READ/READ_ACP = HIGH; AuthenticatedUsers WRITE/FULL_CONTROL = HIGH; AuthenticatedUsers READ/READ_ACP = MEDIUM.",
            String.join(" | ", riskyEvidence),
            "Legacy S3 ACLs granting permissions to AllUsers expose the bucket to anyone on the internet, and AuthenticatedUsers allows any authenticated AWS account globally to access it.",
            "Remove public ACL grants and prefer disabling ACLs entirely by setting Object Ownership to 'Bucket owner enforced'. Manage access via IAM and bucket policies instead.",
            "1. Open AWS S3 Console > Buckets > " + inspection.bucketName() + " > Permissions.\n"
                + "2. Under 'Object Ownership', consider setting 'ACLs disabled (Bucket owner enforced)'.\n"
                + "3. Or under 'Access control list (ACL)', edit and remove grants for 'Everyone (public access)' and 'Authenticated users group'.\n"
                + "4. Save changes.\n"
                + "CLI: aws s3api put-bucket-acl --bucket " + inspection.bucketName() + " --acl private",
            "Click 'Verify Fix' in ADOUD. ADOUD will re-check Object Ownership and GetBucketAcl and resolve this finding only when risky grants are removed or ACLs are disabled."
        );
    }

    private Severity maxSeverity(Severity current, Severity candidate) {
        if (current == null || candidate.getRiskWeight() > current.getRiskWeight()) {
            return candidate;
        }
        return current;
    }
}
