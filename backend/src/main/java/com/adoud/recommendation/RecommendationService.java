package com.adoud.recommendation;

import com.adoud.integration.dto.UnifiedFindingDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

/**
 * Centralized Common Recommendation Engine for all five ADOUD modules:
 * S3, EC2, IAM, CloudTrail, and CloudWatch.
 * Generates deterministic, actionable recommendations and remediation steps,
 * prevents duplicate active records, and persists results to Supabase/PostgreSQL.
 */
@Service
public class RecommendationService {

    public record RuleAdvice(String severity, String recommendation, String remediationSteps) {}

    private final SecurityRecommendationRepository repository;

    public RecommendationService(SecurityRecommendationRepository repository) {
        this.repository = repository;
    }

    /**
     * Evaluates an issue from any of the 5 AWS modules and returns enriched SecurityIssue advice.
     * Handles unknown issue types safely without fabricating findings.
     */
    public SecurityIssue evaluate(SecurityIssue raw) {
        if (raw == null) {
            throw new IllegalArgumentException("SecurityIssue must not be null");
        }
        String module = normalizeModule(raw.moduleName());
        String issueType = raw.issueType() != null ? raw.issueType().trim() : "UNKNOWN";
        RuleAdvice advice = resolveAdvice(module, issueType, raw.description());

        String severity = isValidSeverity(raw.severity()) ? raw.severity().toUpperCase(Locale.ROOT) : advice.severity();
        String recommendation = (raw.recommendation() != null && !raw.recommendation().isBlank())
            ? raw.recommendation() : advice.recommendation();
        String steps = (raw.remediationSteps() != null && !raw.remediationSteps().isBlank())
            ? raw.remediationSteps() : advice.remediationSteps();
        String status = normalizeStatus(raw.status());
        Instant detected = raw.detectedAt() != null ? raw.detectedAt() : Instant.now();

        return new SecurityIssue(
            raw.issueId(),
            module,
            raw.resourceId() != null ? raw.resourceId() : "unknown-resource",
            issueType,
            raw.description() != null ? raw.description() : issueType,
            severity,
            detected,
            recommendation,
            steps,
            status
        );
    }

    /**
     * Evaluates and persists a detected issue into security_recommendations without duplicating active issues.
     */
    @Transactional
    public SecurityRecommendation evaluateAndPersist(SecurityIssue raw) {
        SecurityIssue enriched = evaluate(raw);
        Optional<SecurityRecommendation> existing = repository
            .findFirstByModuleNameIgnoreCaseAndResourceIdAndIssueTypeIgnoreCaseAndStatusNot(
                enriched.moduleName(), enriched.resourceId(), enriched.issueType(), "RESOLVED"
            );

        SecurityRecommendation entity = existing.orElseGet(SecurityRecommendation::new);
        if (entity.getId() == null) {
            entity.setRuleId(enriched.issueId() != null ? enriched.issueId() : enriched.moduleName() + "-" + UUID.randomUUID().toString().substring(0, 8));
            entity.setDetectedAt(enriched.detectedAt());
        }
        entity.setModuleName(enriched.moduleName());
        entity.setResourceId(enriched.resourceId());
        entity.setIssueType(enriched.issueType());
        entity.setTitle(truncate(enriched.description(), 200));
        entity.setIssueDescription(enriched.description());
        entity.setSeverity(enriched.severity());
        entity.setRecommendation(enriched.recommendation());
        entity.setRemediationSteps(enriched.remediationSteps());
        entity.setStatus(enriched.status());
        return repository.save(entity);
    }

    @Transactional
    public List<SecurityRecommendation> syncFromFindings(List<UnifiedFindingDto> findings) {
        if (findings == null || findings.isEmpty()) return List.of();
        List<SecurityRecommendation> saved = new ArrayList<>();
        for (UnifiedFindingDto f : findings) {
            SecurityIssue issue = new SecurityIssue(
                f.findingId(),
                f.moduleName(),
                f.resourceId() != null ? f.resourceId() : f.resourceName(),
                f.title(),
                f.description() != null ? f.description() : f.title(),
                f.severity(),
                f.detectedAt(),
                f.recommendation(),
                null,
                f.status()
            );
            saved.add(evaluateAndPersist(issue));
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public List<SecurityRecommendation> listRecommendations(String module, String severity, String status) {
        return repository.findAllByOrderByUpdatedAtDesc().stream()
            .filter(r -> module == null || module.isBlank() || "ALL".equalsIgnoreCase(module) || module.equalsIgnoreCase(r.getModuleName()))
            .filter(r -> severity == null || severity.isBlank() || "ALL".equalsIgnoreCase(severity) || severity.equalsIgnoreCase(r.getSeverity()))
            .filter(r -> status == null || status.isBlank() || "ALL".equalsIgnoreCase(status) || status.equalsIgnoreCase(r.getStatus()))
            .toList();
    }

    @Transactional
    public Optional<SecurityRecommendation> updateStatus(Long id, String status) {
        String normalized = normalizeStatus(status);
        return repository.findById(id).map(entity -> {
            entity.setStatus(normalized);
            return repository.save(entity);
        });
    }

    public RuleAdvice resolveAdvice(String module, String issueType, String description) {
        String m = normalizeModule(module);
        String text = ((issueType != null ? issueType : "") + " " + (description != null ? description : "")).toLowerCase(Locale.ROOT);

        return switch (m) {
            case "S3" -> resolveS3(text);
            case "EC2" -> resolveEc2(text);
            case "IAM" -> resolveIam(text);
            case "CLOUDTRAIL" -> resolveCloudTrail(text);
            case "CLOUDWATCH" -> resolveCloudWatch(text);
            default -> new RuleAdvice(
                "MEDIUM",
                "Review the detected cloud resource configuration and apply least-privilege security controls.",
                "1. Inspect the flagged resource in AWS Console.\n2. Verify configuration against organizational security baselines.\n3. Apply the required fix and re-scan in ADOUD."
            );
        };
    }

    private RuleAdvice resolveS3(String text) {
        if (text.contains("public") || text.contains("block public access") || text.contains("s3-pab") || text.contains("acl")) {
            return new RuleAdvice(
                "HIGH",
                "Enable S3 Block Public Access.",
                "1. Open AWS S3 Console > Buckets > select bucket > Permissions.\n2. Click Edit under Block public access (bucket settings).\n3. Enable all 4 Block Public Access checkboxes and save.\n4. Re-scan and click Verify Fix in ADOUD."
            );
        }
        if (text.contains("policy") || text.contains("s3-pol")) {
            return new RuleAdvice(
                "HIGH",
                "Review and restrict bucket policy permissions.",
                "1. Open AWS S3 Console > Permissions > Bucket policy.\n2. Remove wildcard Principal '*' Allow statements or add strict Condition clauses.\n3. Save the policy and verify in ADOUD."
            );
        }
        if (text.contains("encrypt") || text.contains("s3-enc")) {
            return new RuleAdvice(
                "MEDIUM",
                "Enable server-side encryption.",
                "1. Open AWS S3 Console > Properties > Default encryption.\n2. Enable SSE-S3 (AES256) or SSE-KMS.\n3. Save changes and verify in ADOUD."
            );
        }
        if (text.contains("version") || text.contains("s3-ver")) {
            return new RuleAdvice(
                "LOW",
                "Enable bucket versioning.",
                "1. Open AWS S3 Console > Properties > Bucket Versioning.\n2. Select Enable and save changes.\n3. Verify in ADOUD."
            );
        }
        if (text.contains("logging") || text.contains("s3-log")) {
            return new RuleAdvice(
                "LOW",
                "Enable S3 server access logging.",
                "1. Open AWS S3 Console > Properties > Server access logging.\n2. Enable logging to a dedicated access-log bucket.\n3. Verify in ADOUD."
            );
        }
        if (text.contains("unauthorized")) {
            return new RuleAdvice(
                "CRITICAL",
                "Review access permissions and investigate suspicious activity.",
                "1. Audit bucket policy, ACLs, and IAM roles with access.\n2. Rotate exposed credentials and review S3/CloudTrail access logs.\n3. Restrict access and verify."
            );
        }
        return defaultAdvice("S3");
    }

    private RuleAdvice resolveEc2(String text) {
        if (text.contains("security group") || text.contains("ssh") || text.contains("0.0.0.0/0") || text.contains("port") || text.contains("ec2-sg")) {
            return new RuleAdvice(
                "CRITICAL",
                "Restrict unnecessary inbound and outbound rules.",
                "1. Open AWS EC2 Console > Security Groups.\n2. Remove 0.0.0.0/0 ingress rules on sensitive ports (22, 3389, DB ports).\n3. Scope rules to trusted VPN/corporate CIDRs and verify."
            );
        }
        if (text.contains("imds")) {
            return new RuleAdvice(
                "HIGH",
                "Enforce IMDSv2 on EC2 instances.",
                "1. Open AWS EC2 Console > Instances > Actions > Instance settings > Modify instance metadata options.\n2. Set IMDSv2 to Required (HttpTokens=required).\n3. Save and verify."
            );
        }
        if (text.contains("cpu")) {
            return new RuleAdvice(
                "MEDIUM",
                "Investigate unusual processes and optimize resource usage.",
                "1. Connect to the EC2 instance via SSM Session Manager.\n2. Inspect top CPU processes (top/htop) for runaway jobs or unauthorized miners.\n3. Optimize workload or resize instance."
            );
        }
        if (text.contains("unexpected") || text.contains("unauthorized")) {
            return new RuleAdvice(
                "HIGH",
                "Verify the instance and terminate it if unauthorized.",
                "1. Check CloudTrail RunInstances event to identify who launched the instance.\n2. Isolate its security group if suspicious.\n3. Terminate unauthorized instances after confirmation."
            );
        }
        if (text.contains("network")) {
            return new RuleAdvice(
                "HIGH",
                "Investigate suspicious inbound and outbound traffic.",
                "1. Review VPC Flow Logs for unexpected external IPs or data exfiltration.\n2. Tighten NACL and Security Group rules.\n3. Monitor traffic metrics."
            );
        }
        if (text.contains("unnecessary") || text.contains("idle") || text.contains("running")) {
            return new RuleAdvice(
                "LOW",
                "Stop or terminate the instance if no longer required.",
                "1. Confirm with the workload owner whether the instance is needed.\n2. Create an AMI/snapshot backup if required.\n3. Stop or terminate the idle instance."
            );
        }
        return defaultAdvice("EC2");
    }

    private RuleAdvice resolveIam(String text) {
        if (text.contains("mfa")) {
            return new RuleAdvice(
                "HIGH",
                "Enable multi-factor authentication.",
                "1. Open AWS IAM Console > Users > Security credentials.\n2. Assign a hardware or virtual MFA device.\n3. Enforce MFA via IAM policy and verify."
            );
        }
        if (text.contains("excessive") || text.contains("admin") || text.contains("*:*") || text.contains("wildcard") || text.contains("iam-pol")) {
            return new RuleAdvice(
                "HIGH",
                "Apply the principle of least privilege.",
                "1. Open AWS IAM Console > Policies / Roles.\n2. Replace AdministratorAccess or *:* permissions with specific service actions and resource ARNs.\n3. Detach unused policies and verify."
            );
        }
        if (text.contains("unused")) {
            return new RuleAdvice(
                "MEDIUM",
                "Review and disable unused accounts.",
                "1. Check IAM Credential Report for last console/access-key usage.\n2. Deactivate unused access keys and console profiles.\n3. Delete confirmed obsolete IAM users."
            );
        }
        if (text.contains("suspicious") || text.contains("login")) {
            return new RuleAdvice(
                "CRITICAL",
                "Investigate login history and secure the account.",
                "1. Inspect CloudTrail ConsoleLogin events and source IPs.\n2. Rotate IAM passwords and active access keys.\n3. Enforce MFA and revoke active sessions."
            );
        }
        if (text.contains("permissive") || text.contains("policy")) {
            return new RuleAdvice(
                "HIGH",
                "Restrict unnecessary permissions.",
                "1. Run IAM Access Analyzer on the policy.\n2. Remove broad resource wildcards and unused actions.\n3. Re-scan IAM in ADOUD."
            );
        }
        return defaultAdvice("IAM");
    }

    private RuleAdvice resolveCloudTrail(String text) {
        if (text.contains("logging disabled") || text.contains("disabled") || text.contains("no trail")) {
            return new RuleAdvice(
                "CRITICAL",
                "Enable CloudTrail logging.",
                "1. Open AWS CloudTrail Console > Trails > Create trail.\n2. Enable multi-region logging and log file validation.\n3. Store logs in a protected S3 bucket."
            );
        }
        if (text.contains("not configured") || text.contains("misconfigured")) {
            return new RuleAdvice(
                "HIGH",
                "Review and correct trail configuration.",
                "1. Verify multi-region trail status, S3 destination permissions, and KMS encryption.\n2. Enable log file integrity validation.\n3. Re-collect CloudTrail status."
            );
        }
        if (text.contains("management event")) {
            return new RuleAdvice(
                "HIGH",
                "Enable management event logging.",
                "1. Edit the CloudTrail trail > Events.\n2. Enable Management events for both Read and Write API activity.\n3. Save and verify."
            );
        }
        if (text.contains("data event")) {
            return new RuleAdvice(
                "MEDIUM",
                "Configure data event logging for required resources.",
                "1. Edit the CloudTrail trail > Data events.\n2. Add S3/Lambda selectors for sensitive buckets and functions.\n3. Save changes."
            );
        }
        if (text.contains("root") || text.contains("unexpected") || text.contains("config") || text.contains("security group") || text.contains("change")) {
            return new RuleAdvice(
                "HIGH",
                "Investigate the event history and verify the activity.",
                "1. Open CloudTrail Event History and inspect userIdentity, sourceIPAddress, and requestParameters.\n2. Confirm whether the change was authorized.\n3. Revert unauthorized changes and secure credentials."
            );
        }
        return defaultAdvice("CLOUDTRAIL");
    }

    private RuleAdvice resolveCloudWatch(String text) {
        if (text.contains("cpu")) {
            return new RuleAdvice(
                "MEDIUM",
                "Investigate abnormal resource consumption.",
                "1. Open CloudWatch Metrics > EC2 CPUUtilization for the flagged instance.\n2. Inspect host processes and application logs.\n3. Scale or optimize the workload and verify."
            );
        }
        if (text.contains("network")) {
            return new RuleAdvice(
                "HIGH",
                "Analyse unusual network traffic.",
                "1. Compare NetworkIn/NetworkOut spikes against baseline.\n2. Inspect VPC Flow Logs and security groups.\n3. Block unauthorized endpoints."
            );
        }
        if (text.contains("missing") || text.contains("alarm")) {
            return new RuleAdvice(
                "MEDIUM",
                "Configure appropriate CloudWatch alarms.",
                "1. Open CloudWatch Console > Alarms > Create alarm.\n2. Set CPU, Network, and Error thresholds with SNS notifications.\n3. Verify alarm state."
            );
        }
        if (text.contains("threshold") || text.contains("repeated")) {
            return new RuleAdvice(
                "HIGH",
                "Review resource configuration and monitoring thresholds.",
                "1. Inspect repeated alarm history in CloudWatch.\n2. Tune auto-scaling or threshold sensitivity to eliminate chronic breaches.\n3. Re-evaluate anomalies."
            );
        }
        if (text.contains("abnormal") || text.contains("anomaly") || text.contains("metric")) {
            return new RuleAdvice(
                "MEDIUM",
                "Investigate resource usage and identify the cause.",
                "1. Review CloudWatch metric graphs and correlated log groups.\n2. Identify recent deployments or traffic surges.\n3. Remediate root cause."
            );
        }
        return defaultAdvice("CLOUDWATCH");
    }

    private RuleAdvice defaultAdvice(String module) {
        return new RuleAdvice(
            "MEDIUM",
            "Review the " + module + " security finding and apply recommended hardening controls.",
            "1. Inspect the flagged " + module + " resource.\n2. Apply least-privilege and security baseline settings.\n3. Re-run the " + module + " scan in ADOUD."
        );
    }

    private static String normalizeModule(String module) {
        if (module == null || module.isBlank()) return "UNKNOWN";
        return module.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean isValidSeverity(String sev) {
        if (sev == null) return false;
        return switch (sev.trim().toUpperCase(Locale.ROOT)) {
            case "LOW", "MEDIUM", "HIGH", "CRITICAL" -> true;
            default -> false;
        };
    }

    private static String normalizeStatus(String status) {
        if (status == null || status.isBlank()) return "OPEN";
        return switch (status.trim().toUpperCase(Locale.ROOT)) {
            case "IN_PROGRESS", "IN PROGRESS" -> "IN_PROGRESS";
            case "RESOLVED" -> "RESOLVED";
            default -> "OPEN";
        };
    }

    private static String truncate(String s, int max) {
        if (s == null) return "Security Finding";
        return s.length() <= max ? s : s.substring(0, max);
    }
}
