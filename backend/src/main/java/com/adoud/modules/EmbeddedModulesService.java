package com.adoud.modules;

import com.adoud.config.AdoudS3Properties;
import com.adoud.recommendation.RecommendationService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Provides embedded module state for EC2, IAM, CloudTrail, and CloudWatch when running
 * as a single unified Render/production service. Strictly distinguishes SIMULATED demo
 * mode from unconfigured/disconnected live mode.
 */
@Service
@ConditionalOnProperty(name = "adoud.modules.embedded.enabled", havingValue = "true", matchIfMissing = true)
public class EmbeddedModulesService {

    private final AdoudS3Properties properties;
    private final RecommendationService recommendationService;

    private final List<Map<String, Object>> ec2Instances = new CopyOnWriteArrayList<>();
    private final List<Map<String, Object>> ec2SecGroups = new CopyOnWriteArrayList<>();
    private final List<Map<String, Object>> ec2Findings = new CopyOnWriteArrayList<>();
    private final List<Map<String, Object>> ec2Scans = new CopyOnWriteArrayList<>();

    private final List<Map<String, Object>> iamUsers = new CopyOnWriteArrayList<>();
    private final List<Map<String, Object>> iamGroups = new CopyOnWriteArrayList<>();
    private final List<Map<String, Object>> iamRoles = new CopyOnWriteArrayList<>();
    private final List<Map<String, Object>> iamPolicies = new CopyOnWriteArrayList<>();
    private final List<Map<String, Object>> iamFindings = new CopyOnWriteArrayList<>();
    private final List<Map<String, Object>> iamScans = new CopyOnWriteArrayList<>();

    private final List<Map<String, Object>> ctEvents = new CopyOnWriteArrayList<>();
    private final List<Map<String, Object>> ctFindings = new CopyOnWriteArrayList<>();
    private final List<Map<String, Object>> ctAlerts = new CopyOnWriteArrayList<>();
    private final List<Map<String, Object>> ctRules = new CopyOnWriteArrayList<>();
    private final List<Map<String, Object>> ctHistory = new CopyOnWriteArrayList<>();

    private final List<Map<String, Object>> cwResources = new CopyOnWriteArrayList<>();
    private final List<Map<String, Object>> cwAnomalies = new CopyOnWriteArrayList<>();
    private final List<Map<String, Object>> cwAlerts = new CopyOnWriteArrayList<>();
    private final List<Map<String, Object>> cwFindings = new CopyOnWriteArrayList<>();
    private final List<Map<String, Object>> cwRuns = new CopyOnWriteArrayList<>();

    private volatile Instant lastSync = Instant.now();
    private volatile boolean simulatedActive = false;

    public EmbeddedModulesService(AdoudS3Properties properties, RecommendationService recommendationService) {
        this.properties = properties;
        this.recommendationService = recommendationService;
        seedDemoData();
    }

    public void setSimulatedActive(boolean active) {
        this.simulatedActive = active;
        this.lastSync = Instant.now();
    }

    public boolean isDemoMode() {
        return simulatedActive || "demo".equalsIgnoreCase(properties.getMode());
    }

    private void seedDemoData() {
        ec2Instances.clear(); ec2SecGroups.clear(); ec2Findings.clear(); ec2Scans.clear();
        iamUsers.clear(); iamGroups.clear(); iamRoles.clear(); iamPolicies.clear(); iamFindings.clear(); iamScans.clear();
        ctEvents.clear(); ctFindings.clear(); ctAlerts.clear(); ctRules.clear(); ctHistory.clear();
        cwResources.clear(); cwAnomalies.clear(); cwAlerts.clear(); cwFindings.clear(); cwRuns.clear();
        Instant now = Instant.now();
        String region = properties.getRegion() != null ? properties.getRegion() : "ap-south-1";

        // EC2
        ec2Instances.add(map("id", 1L, "instanceId", "i-0a1b2c3d4e5f001", "name", "adoud-prod-api", "instanceType", "t3.medium", "state", "running", "region", region, "publicIp", "54.210.14.88"));
        ec2Instances.add(map("id", 2L, "instanceId", "i-0a1b2c3d4e5f002", "name", "adoud-worker-01", "instanceType", "t3.small", "state", "running", "region", region, "publicIp", null));
        ec2Instances.add(map("id", 3L, "instanceId", "i-0a1b2c3d4e5f003", "name", "adoud-bastion-legacy", "instanceType", "t2.micro", "state", "stopped", "region", region, "publicIp", "18.204.77.12"));

        ec2SecGroups.add(map("id", 1L, "groupId", "sg-0192837465a", "groupName", "adoud-ssh-open-sg", "vpcId", "vpc-0abc1234", "description", "Allows SSH (22) from 0.0.0.0/0"));
        ec2SecGroups.add(map("id", 2L, "groupId", "sg-0192837465b", "groupName", "adoud-internal-app-sg", "vpcId", "vpc-0abc1234", "description", "Internal VPC traffic only"));

        ec2Findings.add(map("id", 101L, "findingId", "EC2-SG-001", "resourceId", "sg-0192837465a", "title", "SSH port 22 open to 0.0.0.0/0", "severity", "CRITICAL", "status", "OPEN", "recommendation", "Restrict TCP port 22 ingress to corporate VPN CIDR.", "detectedAt", now.minus(2, ChronoUnit.HOURS).toString()));
        ec2Findings.add(map("id", 102L, "findingId", "EC2-IMDS-002", "resourceId", "i-0a1b2c3d4e5f001", "title", "IMDSv2 not enforced on EC2 instance", "severity", "HIGH", "status", "OPEN", "recommendation", "Set HttpTokens=required on instance metadata options.", "detectedAt", now.minus(2, ChronoUnit.HOURS).toString()));

        ec2Scans.add(map("id", 1L, "scanId", "ec2-scan-01", "status", "COMPLETED", "totalResources", 3, "findingsDetected", 2, "startedAt", now.minus(2, ChronoUnit.HOURS).toString(), "completedAt", now.minus(2, ChronoUnit.HOURS).plusSeconds(4).toString()));

        // IAM
        iamUsers.add(map("id", 1L, "userName", "ci-deploy-bot", "arn", "arn:aws:iam::123456789012:user/ci-deploy-bot", "mfaEnabled", false, "createDate", now.minus(30, ChronoUnit.DAYS).toString()));
        iamUsers.add(map("id", 2L, "userName", "sec-admin", "arn", "arn:aws:iam::123456789012:user/sec-admin", "mfaEnabled", true, "createDate", now.minus(90, ChronoUnit.DAYS).toString()));
        iamGroups.add(map("id", 1L, "groupName", "Admins", "arn", "arn:aws:iam::123456789012:group/Admins", "path", "/"));
        iamRoles.add(map("id", 1L, "roleName", "AdoudCrossAccountRole", "arn", "arn:aws:iam::123456789012:role/AdoudCrossAccountRole", "maxSessionDuration", 3600));
        iamPolicies.add(map("id", 1L, "policyName", "WildcardAdminPolicy", "arn", "arn:aws:iam::123456789012:policy/WildcardAdminPolicy", "attachmentCount", 1));

        iamFindings.add(map("id", "IAM-MFA-001", "resourceId", "ci-deploy-bot", "title", "Console/IAM user lacks MFA enabled", "severity", "HIGH", "status", "OPEN", "recommendation", "Enable hardware or virtual MFA for ci-deploy-bot or convert to IAM role.", "detectedAt", now.minus(3, ChronoUnit.HOURS).toString()));
        iamFindings.add(map("id", "IAM-POL-002", "resourceId", "WildcardAdminPolicy", "title", "Customer-managed policy grants *:* on *", "severity", "CRITICAL", "status", "OPEN", "recommendation", "Scope IAM actions and resources to least-privilege ARNs.", "detectedAt", now.minus(3, ChronoUnit.HOURS).toString()));

        iamScans.add(map("id", "iam-scan-01", "status", "COMPLETED", "totalResources", 4, "findingsCount", 2, "startedAt", now.minus(3, ChronoUnit.HOURS).toString()));

        // CloudTrail
        ctEvents.add(map("id", 1L, "eventTime", now.minus(40, ChronoUnit.MINUTES).toString(), "eventName", "ConsoleLogin", "awsService", "signin.amazonaws.com", "username", "root", "sourceIpAddress", "203.0.113.45", "eventOrigin", "SIMULATED"));
        ctEvents.add(map("id", 2L, "eventTime", now.minus(25, ChronoUnit.MINUTES).toString(), "eventName", "PutBucketPolicy", "awsService", "s3.amazonaws.com", "username", "ci-deploy-bot", "sourceIpAddress", "198.51.100.22", "eventOrigin", "SIMULATED"));
        ctEvents.add(map("id", 3L, "eventTime", now.minus(10, ChronoUnit.MINUTES).toString(), "eventName", "AuthorizeSecurityGroupIngress", "awsService", "ec2.amazonaws.com", "username", "sec-admin", "sourceIpAddress", "192.0.2.10", "eventOrigin", "SIMULATED"));

        ctFindings.add(map("id", 201L, "ruleId", "CT-ROOT-001", "resourceId", "root", "title", "Root account ConsoleLogin activity detected", "severity", "CRITICAL", "status", "OPEN", "detectedAt", now.minus(40, ChronoUnit.MINUTES).toString()));
        ctFindings.add(map("id", 202L, "ruleId", "CT-NET-002", "resourceId", "sg-0192837465a", "title", "Security group ingress modified via API", "severity", "MEDIUM", "status", "OPEN", "detectedAt", now.minus(10, ChronoUnit.MINUTES).toString()));

        ctAlerts.add(map("id", 301L, "title", "Root ConsoleLogin from external IP 203.0.113.45", "severity", "CRITICAL", "status", "OPEN", "createdAt", now.minus(40, ChronoUnit.MINUTES).toString()));
        ctRules.add(map("ruleId", "CT-ROOT-001", "name", "Root Account Usage", "severity", "CRITICAL", "enabled", true));
        ctRules.add(map("ruleId", "CT-NET-002", "name", "Security Group Ingress Change", "severity", "MEDIUM", "enabled", true));
        ctHistory.add(map("id", 1L, "status", "COMPLETED", "eventsCollected", 3, "startedAt", now.minus(40, ChronoUnit.MINUTES).toString()));

        // CloudWatch
        cwResources.add(map("id", 1L, "resourceId", "i-0a1b2c3d4e5f001", "resourceName", "adoud-prod-api", "resourceType", "AWS::EC2::Instance", "region", region, "active", true));
        cwResources.add(map("id", 2L, "resourceId", "i-0a1b2c3d4e5f002", "resourceName", "adoud-worker-01", "resourceType", "AWS::EC2::Instance", "region", region, "active", true));

        cwAnomalies.add(map("id", 401L, "resourceId", "i-0a1b2c3d4e5f001", "metricName", "CPUUtilization", "detectionType", "THRESHOLD_SPIKE", "severity", "HIGH", "detectedAt", now.minus(15, ChronoUnit.MINUTES).toString()));
        cwAlerts.add(map("id", 501L, "resourceId", "i-0a1b2c3d4e5f001", "title", "CPUUtilization exceeded 92% for 10m", "severity", "HIGH", "status", "OPEN", "triggeredAt", now.minus(15, ChronoUnit.MINUTES).toString()));
        cwFindings.add(map("id", 601L, "resourceId", "i-0a1b2c3d4e5f001", "title", "Sustained CPU spike anomaly detected on adoud-prod-api", "severity", "HIGH", "status", "OPEN", "detectedAt", now.minus(15, ChronoUnit.MINUTES).toString()));
        cwRuns.add(map("id", 1L, "status", "SUCCESS", "anomaliesDetected", 1, "startedAt", now.minus(15, ChronoUnit.MINUTES).toString(), "completedAt", now.minus(15, ChronoUnit.MINUTES).plusSeconds(2).toString()));
    }

    private static Map<String, Object> map(Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put(String.valueOf(kv[i]), kv[i + 1]);
        }
        return m;
    }

    // ---- EC2 ----
    public Map<String, Object> ec2Dashboard() {
        long running = ec2Instances.stream().filter(i -> "running".equals(i.get("state"))).count();
        long stopped = ec2Instances.stream().filter(i -> "stopped".equals(i.get("state"))).count();
        long open = ec2Findings.stream().filter(f -> "OPEN".equals(f.get("status"))).count();
        long crit = ec2Findings.stream().filter(f -> "OPEN".equals(f.get("status")) && "CRITICAL".equals(f.get("severity"))).count();
        long high = ec2Findings.stream().filter(f -> "OPEN".equals(f.get("status")) && "HIGH".equals(f.get("severity"))).count();
        long med = ec2Findings.stream().filter(f -> "OPEN".equals(f.get("status")) && "MEDIUM".equals(f.get("severity"))).count();
        return map("totalInstances", isDemoMode() ? ec2Instances.size() : 0,
            "runningInstances", isDemoMode() ? running : 0,
            "stoppedInstances", isDemoMode() ? stopped : 0,
            "pendingInstances", 0,
            "totalSecurityGroups", isDemoMode() ? ec2SecGroups.size() : 0,
            "totalFindings", isDemoMode() ? ec2Findings.size() : 0,
            "openFindings", isDemoMode() ? open : 0,
            "criticalFindings", isDemoMode() ? crit : 0,
            "highFindings", isDemoMode() ? high : 0,
            "mediumFindings", isDemoMode() ? med : 0,
            "lastScanTime", lastSync.toString());
    }

    public Map<String, Object> ec2ConnectionStatus() {
        return map("connected", simulatedActive, "demoMode", isDemoMode(), "accountId", isDemoMode() ? "123456789012 (Simulated)" : null, "region", properties.getRegion());
    }

    public List<Map<String, Object>> ec2Instances() { return isDemoMode() ? ec2Instances : List.of(); }
    public List<Map<String, Object>> ec2SecGroups() { return isDemoMode() ? ec2SecGroups : List.of(); }
    public List<Map<String, Object>> ec2Findings() { return isDemoMode() ? enrichSteps("EC2", ec2Findings) : List.of(); }
    public List<Map<String, Object>> ec2Scans() { return isDemoMode() ? ec2Scans : List.of(); }

    public Map<String, Object> runEc2Scan() {
        lastSync = Instant.now();
        ec2Scans.add(0, map("id", ec2Scans.size() + 1L, "scanId", "ec2-scan-" + (ec2Scans.size() + 1), "status", "COMPLETED", "totalResources", isDemoMode() ? ec2Instances.size() : 0, "findingsDetected", isDemoMode() ? ec2Findings.size() : 0, "startedAt", lastSync.toString(), "completedAt", Instant.now().toString()));
        return map("status", "COMPLETED", "mode", isDemoMode() ? "SIMULATED" : "UNCONFIGURED");
    }

    public Map<String, Object> updateEc2FindingStatus(long id, String status) {
        ec2Findings.stream().filter(f -> Objects.equals(String.valueOf(f.get("id")), String.valueOf(id)))
            .findFirst().ifPresent(f -> f.put("status", status));
        return map("id", id, "status", status);
    }

    // ---- IAM ----
    public Map<String, Object> iamOverview() {
        long open = iamFindings.stream().filter(f -> "OPEN".equals(f.get("status"))).count();
        long crit = iamFindings.stream().filter(f -> "OPEN".equals(f.get("status")) && "CRITICAL".equals(f.get("severity"))).count();
        long high = iamFindings.stream().filter(f -> "OPEN".equals(f.get("status")) && "HIGH".equals(f.get("severity"))).count();
        return map("totalUsers", isDemoMode() ? iamUsers.size() : 0,
            "totalGroups", isDemoMode() ? iamGroups.size() : 0,
            "totalRoles", isDemoMode() ? iamRoles.size() : 0,
            "totalPolicies", isDemoMode() ? iamPolicies.size() : 0,
            "totalFindings", isDemoMode() ? iamFindings.size() : 0,
            "openFindings", isDemoMode() ? open : 0,
            "criticalFindings", isDemoMode() ? crit : 0,
            "highFindings", isDemoMode() ? high : 0,
            "scanMode", isDemoMode() ? "SIMULATED" : "UNCONFIGURED",
            "lastScanAt", lastSync.toString());
    }

    public List<Map<String, Object>> iamUsers() { return isDemoMode() ? iamUsers : List.of(); }
    public List<Map<String, Object>> iamGroups() { return isDemoMode() ? iamGroups : List.of(); }
    public List<Map<String, Object>> iamRoles() { return isDemoMode() ? iamRoles : List.of(); }
    public List<Map<String, Object>> iamPolicies() { return isDemoMode() ? iamPolicies : List.of(); }
    public List<Map<String, Object>> iamFindings() { return isDemoMode() ? enrichSteps("IAM", iamFindings) : List.of(); }
    public List<Map<String, Object>> iamScans() { return isDemoMode() ? iamScans : List.of(); }

    public Map<String, Object> runIamScan() {
        lastSync = Instant.now();
        iamScans.add(0, map("id", "iam-scan-" + (iamScans.size() + 1), "status", "COMPLETED", "totalResources", isDemoMode() ? iamUsers.size() + iamRoles.size() : 0, "findingsCount", isDemoMode() ? iamFindings.size() : 0, "startedAt", lastSync.toString()));
        return map("status", "COMPLETED");
    }

    public Map<String, Object> updateIamFindingStatus(String id, String status) {
        iamFindings.stream().filter(f -> id.equals(String.valueOf(f.get("id"))))
            .findFirst().ifPresent(f -> f.put("status", status));
        return map("id", id, "status", status);
    }

    // ---- CloudTrail ----
    public Map<String, Object> ctSummary() {
        long openF = ctFindings.stream().filter(f -> "OPEN".equals(f.get("status"))).count();
        long openA = ctAlerts.stream().filter(a -> "OPEN".equals(a.get("status"))).count();
        return map("totalEventsCollected", isDemoMode() ? ctEvents.size() : 0,
            "eventsAnalysed", isDemoMode() ? ctEvents.size() : 0,
            "failedEventsCount", 0,
            "findingSummary", map("totalFindings", isDemoMode() ? ctFindings.size() : 0, "byStatus", map("OPEN", isDemoMode() ? openF : 0)),
            "alertSummary", map("totalAlerts", isDemoMode() ? ctAlerts.size() : 0, "byStatus", map("OPEN", isDemoMode() ? openA : 0)));
    }

    public Map<String, Object> ctStatus() {
        String mode = simulatedActive ? "LOCALSTACK" : (isDemoMode() ? "SIMULATED" : "UNCONFIGURED");
        String state = (simulatedActive || isDemoMode()) ? "SIMULATED_READY" : "AWAITING_AWS_COLLECTOR";
        return map("mode", mode, "configurationState", state, "lastSuccessfulRunAt", lastSync.toString());
    }

    public List<Map<String, Object>> ctEvents() { return isDemoMode() ? ctEvents : List.of(); }
    public List<Map<String, Object>> ctFindings() { return isDemoMode() ? enrichSteps("CLOUDTRAIL", ctFindings) : List.of(); }
    public List<Map<String, Object>> ctAlerts() { return isDemoMode() ? ctAlerts : List.of(); }
    public List<Map<String, Object>> ctRules() { return ctRules; }
    public List<Map<String, Object>> ctHistory() { return isDemoMode() ? ctHistory : List.of(); }

    public Map<String, Object> startCtCollection() {
        lastSync = Instant.now();
        ctHistory.add(0, map("id", ctHistory.size() + 1L, "status", "COMPLETED", "eventsCollected", isDemoMode() ? ctEvents.size() : 0, "startedAt", lastSync.toString()));
        return map("status", "COMPLETED");
    }

    public Map<String, Object> updateCtFindingStatus(long id, String status) {
        ctFindings.stream().filter(f -> Objects.equals(String.valueOf(f.get("id")), String.valueOf(id)))
            .findFirst().ifPresent(f -> f.put("status", status));
        return map("id", id, "status", status);
    }

    public Map<String, Object> toggleCtRule(String ruleId, boolean enabled) {
        ctRules.stream().filter(r -> ruleId.equals(r.get("ruleId"))).findFirst().ifPresent(r -> r.put("enabled", enabled));
        return map("ruleId", ruleId, "enabled", enabled);
    }

    // ---- CloudWatch ----
    public Map<String, Object> cwOverview() {
        long openA = cwAlerts.stream().filter(a -> "OPEN".equals(a.get("status"))).count();
        long openF = cwFindings.stream().filter(f -> "OPEN".equals(f.get("status"))).count();
        return map("monitoredResources", isDemoMode() ? cwResources.size() : 0,
            "totalAnomalies", isDemoMode() ? cwAnomalies.size() : 0,
            "openAlerts", isDemoMode() ? openA : 0,
            "openFindings", isDemoMode() ? openF : 0,
            "logGroupCount", isDemoMode() ? 2 : 0,
            "resourcesWithMemoryAgent", isDemoMode() ? 1 : 0,
            "lastRunStatus", isDemoMode() ? "SUCCESS" : "UNCONFIGURED",
            "lastSyncAt", lastSync.toString());
    }

    public Map<String, Object> cwHealth() {
        return map("status", "UP", "dataSource", isDemoMode() ? "SIMULATED" : "UNCONFIGURED");
    }

    public List<Map<String, Object>> cwResources() { return isDemoMode() ? cwResources : List.of(); }
    public List<Map<String, Object>> cwAnomalies() { return isDemoMode() ? cwAnomalies : List.of(); }
    public List<Map<String, Object>> cwAlerts() { return isDemoMode() ? cwAlerts : List.of(); }
    public List<Map<String, Object>> cwFindings() { return isDemoMode() ? enrichSteps("CLOUDWATCH", cwFindings) : List.of(); }

    private List<Map<String, Object>> enrichSteps(String module, List<Map<String, Object>> list) {
        List<Map<String, Object>> out = new ArrayList<>(list.size());
        for (Map<String, Object> item : list) {
            Map<String, Object> copy = new LinkedHashMap<>(item);
            String title = String.valueOf(copy.getOrDefault("title", ""));
            String ruleId = String.valueOf(copy.getOrDefault("ruleId", copy.getOrDefault("findingId", "")));
            var advice = recommendationService.resolveAdvice(module, ruleId, title);
            if (!copy.containsKey("recommendation") || copy.get("recommendation") == null) {
                copy.put("recommendation", advice.recommendation());
            }
            if (!copy.containsKey("remediationSteps") || copy.get("remediationSteps") == null) {
                copy.put("remediationSteps", advice.remediationSteps());
            }
            out.add(copy);
        }
        return out;
    }
    public List<Map<String, Object>> cwRuns() { return isDemoMode() ? cwRuns : List.of(); }

    public Map<String, Object> evaluateCwAnomalies() {
        lastSync = Instant.now();
        cwRuns.add(0, map("id", cwRuns.size() + 1L, "status", "SUCCESS", "anomaliesDetected", isDemoMode() ? cwAnomalies.size() : 0, "startedAt", lastSync.toString(), "completedAt", Instant.now().toString()));
        return map("status", "SUCCESS");
    }

    public Map<String, Object> updateCwAlertStatus(long id, String status) {
        cwAlerts.stream().filter(a -> Objects.equals(String.valueOf(a.get("id")), String.valueOf(id)))
            .findFirst().ifPresent(a -> a.put("status", status));
        return map("id", id, "status", status);
    }

    public Map<String, Object> updateCwFindingStatus(long id, String status) {
        cwFindings.stream().filter(f -> Objects.equals(String.valueOf(f.get("id")), String.valueOf(id)))
            .findFirst().ifPresent(f -> f.put("status", status));
        return map("id", id, "status", status);
    }

    public Map<String, Object> simulateAllModuleErrors() {
        this.simulatedActive = true;
        seedDemoData();
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        Instant now = Instant.now();

        List<Map<String, Object>> ec2Pool = new ArrayList<>(List.of(
            map("id", 101L, "findingId", "EC2-SG-001", "resourceId", "sg-0192837465a", "title", "SSH port 22 open to 0.0.0.0/0", "severity", "CRITICAL", "status", "OPEN", "recommendation", "Restrict TCP port 22 ingress to corporate VPN CIDR.", "detectedAt", now.toString()),
            map("id", 102L, "findingId", "EC2-IMDS-002", "resourceId", "i-0a1b2c3d4e5f001", "title", "IMDSv2 not enforced on EC2 instance", "severity", "HIGH", "status", "OPEN", "recommendation", "Set HttpTokens=required on instance metadata options.", "detectedAt", now.toString()),
            map("id", 103L, "findingId", "EC2-IDLE-003", "resourceId", "i-0a1b2c3d4e5f002", "title", "Unnecessary running EC2 instance with low CPU", "severity", "MEDIUM", "status", "OPEN", "recommendation", "Stop or terminate the instance if no longer required.", "detectedAt", now.toString())
        ));
        Collections.shuffle(ec2Pool, rng);
        ec2Findings.clear();
        ec2Findings.addAll(ec2Pool.subList(0, rng.nextInt(1, ec2Pool.size() + 1)));

        List<Map<String, Object>> iamPool = new ArrayList<>(List.of(
            map("id", "IAM-MFA-001", "resourceId", "ci-deploy-bot", "title", "Console/IAM user lacks MFA enabled", "severity", "HIGH", "status", "OPEN", "recommendation", "Enable hardware or virtual MFA for ci-deploy-bot or convert to IAM role.", "detectedAt", now.toString()),
            map("id", "IAM-POL-002", "resourceId", "WildcardAdminPolicy", "title", "Customer-managed policy grants *:* on *", "severity", "CRITICAL", "status", "OPEN", "recommendation", "Scope IAM actions and resources to least-privilege ARNs.", "detectedAt", now.toString()),
            map("id", "IAM-KEY-003", "resourceId", "ci-deploy-bot", "title", "Unused IAM user access key older than 90 days", "severity", "MEDIUM", "status", "OPEN", "recommendation", "Rotate or deactivate unused IAM access keys.", "detectedAt", now.toString())
        ));
        Collections.shuffle(iamPool, rng);
        iamFindings.clear();
        iamFindings.addAll(iamPool.subList(0, rng.nextInt(1, iamPool.size() + 1)));

        List<Map<String, Object>> ctPool = new ArrayList<>(List.of(
            map("id", 201L, "ruleId", "CT-ROOT-001", "resourceId", "root", "title", "Root account ConsoleLogin activity detected", "severity", "CRITICAL", "status", "OPEN", "detectedAt", now.toString()),
            map("id", 202L, "ruleId", "CT-NET-002", "resourceId", "sg-0192837465a", "title", "Security group ingress modified via API", "severity", "MEDIUM", "status", "OPEN", "detectedAt", now.toString()),
            map("id", 203L, "ruleId", "CT-LOG-003", "resourceId", "adoud-org-trail", "title", "CloudTrail data events logging not configured", "severity", "HIGH", "status", "OPEN", "detectedAt", now.toString())
        ));
        Collections.shuffle(ctPool, rng);
        ctFindings.clear();
        ctFindings.addAll(ctPool.subList(0, rng.nextInt(1, ctPool.size() + 1)));
        ctAlerts.forEach(a -> a.put("status", "OPEN"));

        List<Map<String, Object>> cwPool = new ArrayList<>(List.of(
            map("id", 601L, "resourceId", "i-0a1b2c3d4e5f001", "title", "Sustained CPU spike anomaly detected on adoud-prod-api", "severity", "HIGH", "status", "OPEN", "detectedAt", now.toString()),
            map("id", 602L, "resourceId", "i-0a1b2c3d4e5f002", "title", "High outbound network activity threshold exceeded", "severity", "MEDIUM", "status", "OPEN", "detectedAt", now.toString())
        ));
        Collections.shuffle(cwPool, rng);
        cwFindings.clear();
        cwFindings.addAll(cwPool.subList(0, rng.nextInt(1, cwPool.size() + 1)));
        cwAlerts.forEach(a -> a.put("status", "OPEN"));

        lastSync = now;
        return map(
            "ec2Open", ec2Findings.size(),
            "iamOpen", iamFindings.size(),
            "cloudTrailOpen", ctFindings.size(),
            "cloudWatchOpen", cwFindings.size()
        );
    }

    public void resetAllModules() {
        this.simulatedActive = false;
        ec2Instances.clear(); ec2SecGroups.clear(); ec2Findings.clear(); ec2Scans.clear();
        iamUsers.clear(); iamGroups.clear(); iamRoles.clear(); iamPolicies.clear(); iamFindings.clear(); iamScans.clear();
        ctEvents.clear(); ctFindings.clear(); ctAlerts.clear(); ctRules.clear(); ctHistory.clear();
        cwResources.clear(); cwAnomalies.clear(); cwAlerts.clear(); cwFindings.clear(); cwRuns.clear();
        lastSync = Instant.now();
    }

    public Map<String, Object> resolveAllModuleFindings() {
        this.simulatedActive = true;
        lastSync = Instant.now();
        ec2Findings.forEach(f -> f.put("status", "RESOLVED"));
        iamFindings.forEach(f -> f.put("status", "RESOLVED"));
        ctFindings.forEach(f -> f.put("status", "RESOLVED"));
        ctAlerts.forEach(a -> a.put("status", "ACKNOWLEDGED"));
        cwFindings.forEach(f -> f.put("status", "RESOLVED"));
        cwAlerts.forEach(a -> a.put("status", "ACKNOWLEDGED"));
        return map(
            "ec2Resolved", ec2Findings.size(),
            "iamResolved", iamFindings.size(),
            "cloudTrailResolved", ctFindings.size(),
            "cloudWatchResolved", cwFindings.size()
        );
    }
}
