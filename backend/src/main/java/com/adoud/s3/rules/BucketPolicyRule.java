package com.adoud.s3.rules;

import com.adoud.s3.rules.PolicyAnalyzer.PolicyAnalysisResult;
import com.adoud.s3.rules.PolicyAnalyzer.PolicyIssue;
import com.adoud.s3.scanner.BucketInspectionResult;
import com.adoud.s3.scanner.ConfigResult;
import com.adoud.s3.scanner.ConfigState;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.stream.Collectors;

@Component
public class BucketPolicyRule implements S3SecurityRule {

    public static final String RULE_ID = "S3-POL-001";
    public static final String CATEGORY = "BUCKET_POLICY";

    private final PolicyAnalyzer policyAnalyzer;

    public BucketPolicyRule(PolicyAnalyzer policyAnalyzer) {
        this.policyAnalyzer = policyAnalyzer;
    }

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
        ConfigResult<String> res = inspection.bucketPolicy();

        if (res.state() == ConfigState.ACCESS_DENIED || res.state() == ConfigState.ERROR
            || res.state() == ConfigState.UNSUPPORTED) {
            return RuleEvaluationResult.inconclusive(RULE_ID, CATEGORY,
                "Bucket policy could not be verified (" + res.state() + "): " + res.message());
        }

        if (res.state() == ConfigState.NOT_CONFIGURED || res.value() == null || res.value().isBlank()) {
            return RuleEvaluationResult.passed(RULE_ID, CATEGORY, "No bucket policy attached.");
        }

        PolicyAnalysisResult analysis = policyAnalyzer.analyze(res.value());
        if (!analysis.parseSucceeded()) {
            return RuleEvaluationResult.inconclusive(RULE_ID, CATEGORY, analysis.parseError());
        }

        if (analysis.issues().isEmpty()) {
            return RuleEvaluationResult.passed(RULE_ID, CATEGORY,
                "Analyzed " + analysis.statementCount() + " policy statement(s); no risky Allow statements detected.");
        }

        Severity highest = analysis.issues().stream()
            .map(PolicyIssue::severity)
            .max(Comparator.comparingInt(Severity::getRiskWeight))
            .orElse(Severity.MEDIUM);

        String evidence = analysis.issues().stream()
            .map(PolicyIssue::evidence)
            .collect(Collectors.joining(" | "));

        boolean hasPublicWrite = analysis.issues().stream()
            .anyMatch(i -> "UNRESTRICTED_PUBLIC_WRITE".equals(i.category()));
        boolean hasPublicRead = analysis.issues().stream()
            .anyMatch(i -> "UNRESTRICTED_PUBLIC_READ".equals(i.category()));

        String title;
        String basis;
        if (hasPublicWrite) {
            title = "Potentially Public Write/Admin Bucket Policy";
            basis = "Defined Rule S3-POL-001: Allow statement with wildcard Principal '*' and write/admin/wildcard action without restrictive Condition is rated CRITICAL.";
        } else if (hasPublicRead) {
            title = "Potentially Public Read Bucket Policy";
            basis = "Defined Rule S3-POL-001: Allow statement with wildcard Principal '*' and read/list action without restrictive Condition is rated HIGH.";
        } else {
            title = "Overly Broad or Conditional Wildcard Bucket Policy";
            basis = "Defined Rule S3-POL-001: Wildcard action ('s3:*') to a specific principal or wildcard principal with a Condition block requires least-privilege review and is rated MEDIUM.";
        }

        return RuleEvaluationResult.finding(
            RULE_ID, CATEGORY,
            title,
            "Bucket policy for '" + inspection.bucketName() + "' contains " + analysis.issues().size()
                + " statement(s) that may grant unintended public or overly broad access. Deny statements (such as TLS enforcement) were excluded from risk flagging.",
            highest,
            basis,
            evidence,
            "Overly permissive bucket policies can expose sensitive objects to unauthorized actors, allow data tampering or deletion, or violate least-privilege principles. Note: Effective public access also depends on account- and bucket-level Block Public Access.",
            "Review the flagged policy statement(s). Replace wildcard principals ('*') with specific IAM principals/roles, restrict actions to the minimum required S3 operations, and add appropriate Condition clauses (e.g., aws:SourceVpce, aws:PrincipalOrgID).",
            "1. Open AWS S3 Console > Buckets > " + inspection.bucketName() + " > Permissions > Bucket policy.\n"
                + "2. Inspect the statement SID(s) listed in Evidence.\n"
                + "3. Remove public Allow statements or scope Principal, Action, and Condition to authorized identities only.\n"
                + "4. Verify Block Public Access settings are enabled if the bucket should remain private.",
            "Click 'Verify Fix' in ADOUD after saving the updated policy. ADOUD will retrieve the latest policy via GetBucketPolicy and re-run PolicyAnalyzer."
        );
    }
}
