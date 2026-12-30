package com.adoud.integration.service;

import com.adoud.dashboard.dto.ServiceStatusDto;
import com.adoud.entity.AuditLog;
import com.adoud.entity.CloudConnection;
import com.adoud.entity.S3Bucket;
import com.adoud.entity.S3ScanHistory;
import com.adoud.entity.S3SecurityFinding;
import com.adoud.environment.service.EnvironmentService;
import com.adoud.integration.dto.CentralScanResultDto;
import com.adoud.integration.dto.CentralScanResultDto.ModuleScanOutcome;
import com.adoud.integration.dto.UnifiedFindingDto;
import com.adoud.integration.dto.UnifiedResourceDto;
import com.adoud.recommendation.RecommendationService;
import com.adoud.repository.*;
import com.adoud.s3.dto.S3ScanHistoryDto;
import com.adoud.s3.scanner.S3BucketProvider;
import com.adoud.s3.service.S3AuditService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * Central Integration Layer connecting all five ADOUD security modules:
 * S3 (local), IAM (8081), EC2 (8082), CloudTrail (8083), and CloudWatch (8084).
 * Performs real HTTP health probes, cross-module scans, and live data aggregation.
 */
@Service
public class CentralIntegrationService {

    private static final Logger log = LoggerFactory.getLogger(CentralIntegrationService.class);

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final S3AuditService s3AuditService;
    private final S3BucketRepository s3BucketRepository;
    private final S3SecurityFindingRepository s3FindingRepository;
    private final S3ScanHistoryRepository s3ScanRepository;
    private final CloudConnectionRepository connectionRepository;
    private final AuditLogRepository auditLogRepository;
    private final S3BucketProvider s3BucketProvider;
    private final EnvironmentService environmentService;
    private final RecommendationService recommendationService;

    @Value("${adoud.modules.iam-url:http://localhost:8081/api/iam}")
    private String iamBaseUrl;

    @Value("${adoud.modules.ec2-url:http://localhost:8082/api/ec2}")
    private String ec2BaseUrl;

    @Value("${adoud.modules.cloudtrail-url:http://localhost:8083/api/cloudtrail}")
    private String cloudTrailBaseUrl;

    @Value("${adoud.modules.cloudwatch-url:http://localhost:8084/api/v1/cloudwatch}")
    private String cloudWatchBaseUrl;

    public CentralIntegrationService(
        ObjectMapper objectMapper,
        S3AuditService s3AuditService,
        S3BucketRepository s3BucketRepository,
        S3SecurityFindingRepository s3FindingRepository,
        S3ScanHistoryRepository s3ScanRepository,
        CloudConnectionRepository connectionRepository,
        AuditLogRepository auditLogRepository,
        S3BucketProvider s3BucketProvider,
        EnvironmentService environmentService,
        RecommendationService recommendationService
    ) {
        HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(2500))
            .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofMillis(12000));
        this.restTemplate = new RestTemplate(factory);
        this.objectMapper = objectMapper;
        this.s3AuditService = s3AuditService;
        this.s3BucketRepository = s3BucketRepository;
        this.s3FindingRepository = s3FindingRepository;
        this.s3ScanRepository = s3ScanRepository;
        this.connectionRepository = connectionRepository;
        this.auditLogRepository = auditLogRepository;
        this.s3BucketProvider = s3BucketProvider;
        this.environmentService = environmentService;
        this.recommendationService = recommendationService;
    }

    public List<ServiceStatusDto> getAllModuleStatuses() {
        CompletableFuture<ServiceStatusDto> s3F = CompletableFuture.supplyAsync(this::probeS3);
        CompletableFuture<ServiceStatusDto> ec2F = CompletableFuture.supplyAsync(this::probeEc2);
        CompletableFuture<ServiceStatusDto> iamF = CompletableFuture.supplyAsync(this::probeIam);
        CompletableFuture<ServiceStatusDto> ctF = CompletableFuture.supplyAsync(this::probeCloudTrail);
        CompletableFuture<ServiceStatusDto> cwF = CompletableFuture.supplyAsync(this::probeCloudWatch);

        return List.of(s3F.join(), ec2F.join(), iamF.join(), ctF.join(), cwF.join());
    }

    public List<UnifiedFindingDto> getAllFindings(String moduleFilter, String severityFilter, String statusFilter) {
        List<UnifiedFindingDto> all = new ArrayList<>();

        String envId = environmentService.getActiveEnvironmentId();
        if (matchesModule(moduleFilter, "S3")) {
            for (S3SecurityFinding f : s3FindingRepository.findByEnvironmentId(envId)) {
                var advice = recommendationService.resolveAdvice("S3", f.getRuleId(), f.getTitle());
                String rec = (f.getRecommendation() != null && !f.getRecommendation().isBlank())
                    ? f.getRecommendation() : advice.recommendation();
                String steps = (f.getRemediationSteps() != null && !f.getRemediationSteps().isBlank())
                    ? f.getRemediationSteps() : advice.remediationSteps();
                all.add(new UnifiedFindingDto(
                    f.getFindingCode(), "S3", f.getBucketName(), f.getBucketName(),
                    f.getTitle(), f.getDescription(), f.getSeverity(), f.getStatus(),
                    rec, steps, f.getDetectedAt(), f.getUpdatedAt(), f.getId()
                ));
            }
        }
        if (matchesModule(moduleFilter, "IAM")) {
            all.addAll(fetchIamFindings());
        }
        if (matchesModule(moduleFilter, "EC2")) {
            all.addAll(fetchEc2Findings());
        }
        if (matchesModule(moduleFilter, "CLOUDTRAIL")) {
            all.addAll(fetchCloudTrailFindings());
        }
        if (matchesModule(moduleFilter, "CLOUDWATCH")) {
            all.addAll(fetchCloudWatchFindings());
        }

        return all.stream()
            .filter(f -> severityFilter == null || severityFilter.isBlank() || "ALL".equalsIgnoreCase(severityFilter)
                || severityFilter.equalsIgnoreCase(f.severity()))
            .filter(f -> statusFilter == null || statusFilter.isBlank() || "ALL".equalsIgnoreCase(statusFilter)
                || statusFilter.equalsIgnoreCase(f.status()))
            .sorted(Comparator.comparing(UnifiedFindingDto::detectedAt, Comparator.nullsLast(Comparator.reverseOrder())))
            .toList();
    }

    public List<UnifiedResourceDto> getAllResources() {
        List<UnifiedResourceDto> resources = new ArrayList<>();

        String envId = environmentService.getActiveEnvironmentId();
        for (S3Bucket b : s3BucketRepository.findByEnvironmentId(envId)) {
            resources.add(new UnifiedResourceDto(
                b.getBucketName(), b.getBucketName(), "S3", "S3_BUCKET",
                b.getRegion(), b.getSecurityStatus(), b.getDataSource()
            ));
        }

        JsonNode ec2Inst = getJson(ec2BaseUrl + "/instances");
        if (ec2Inst != null && ec2Inst.isArray()) {
            for (JsonNode n : ec2Inst) {
                resources.add(new UnifiedResourceDto(
                    text(n, "instanceId"), textOr(n, "name", text(n, "instanceId")),
                    "EC2", "EC2_INSTANCE", text(n, "region"), text(n, "state"), "EC2_MODULE"
                ));
            }
        }

        JsonNode iamUsers = unwrapData(getJson(iamBaseUrl + "/users"));
        if (iamUsers != null && iamUsers.isArray()) {
            for (JsonNode n : iamUsers) {
                String name = textOr(n, "userName", text(n, "name"));
                resources.add(new UnifiedResourceDto(
                    textOr(n, "arn", name), name, "IAM", "IAM_USER",
                    "global", n.path("mfaEnabled").asBoolean(false) ? "MFA_ENABLED" : "NO_MFA", "IAM_MODULE"
                ));
            }
        }

        JsonNode cwRes = unwrapData(getJson(cloudWatchBaseUrl + "/resources"));
        if (cwRes != null) {
            JsonNode items = cwRes.isArray() ? cwRes : cwRes.path("items");
            if (items.isArray()) {
                for (JsonNode n : items) {
                    resources.add(new UnifiedResourceDto(
                        textOr(n, "resourceId", text(n, "id")),
                        textOr(n, "resourceName", text(n, "resourceId")),
                        "CLOUDWATCH", textOr(n, "resourceType", "MONITORED_RESOURCE"),
                        textOr(n, "region", "us-east-1"),
                        n.path("active").asBoolean(true) ? "ACTIVE" : "INACTIVE",
                        textOr(n, "dataSource", "CLOUDWATCH")
                    ));
                }
            }
        }

        return resources;
    }

    public List<S3ScanHistoryDto> getAllScanHistory() {
        List<S3ScanHistoryDto> scans = new ArrayList<>();
        String envId = environmentService.getActiveEnvironmentId();
        for (S3ScanHistory s : s3ScanRepository.findByEnvironmentIdOrderByStartedAtDesc(envId)) {
            scans.add(s3AuditService.toScanHistoryDto(s));
        }

        JsonNode iamScans = unwrapData(getJson(iamBaseUrl + "/scans"));
        if (iamScans != null && iamScans.isArray()) {
            for (JsonNode n : iamScans) {
                scans.add(new S3ScanHistoryDto(
                    n.path("id").asLong(0), textOr(n, "scanId", "IAM-" + n.path("id").asText()),
                    "IAM", "FULL", "IAM Identities", textOr(n, "status", "COMPLETED"), "IAM_MODULE",
                    n.path("identitiesScanned").asInt(0), n.path("findingsCount").asInt(0), 0, 0,
                    parseInstant(text(n, "startedAt")), parseInstant(text(n, "completedAt")), null, null
                ));
            }
        }

        JsonNode ec2Scans = getJson(ec2BaseUrl + "/scans/history");
        if (ec2Scans != null && ec2Scans.isArray()) {
            for (JsonNode n : ec2Scans) {
                scans.add(new S3ScanHistoryDto(
                    n.path("id").asLong(0), textOr(n, "scanCode", "EC2-" + n.path("id").asText()),
                    "EC2", textOr(n, "scanType", "FULL"), textOr(n, "region", "us-east-1"),
                    textOr(n, "status", "COMPLETED"), "EC2_MODULE",
                    n.path("instancesScanned").asInt(0), n.path("findingsCount").asInt(0), 0, 0,
                    parseInstant(text(n, "startedAt")), parseInstant(text(n, "completedAt")), null, null
                ));
            }
        }

        JsonNode ctHist = unwrapData(getJson(cloudTrailBaseUrl + "/history?page=0&size=20"));
        if (ctHist != null) {
            JsonNode items = ctHist.has("content") ? ctHist.get("content") : ctHist.path("items");
            if (items.isArray()) {
                for (JsonNode n : items) {
                    scans.add(new S3ScanHistoryDto(
                        n.path("id").asLong(0), textOr(n, "collectionId", "CT-" + n.path("id").asText()),
                        "CLOUDTRAIL", "COLLECTION", "CloudTrail Events", textOr(n, "status", "COMPLETED"),
                        textOr(n, "sourceEnvironment", "LOCALSTACK"),
                        n.path("eventsPersisted").asInt(0), 0, 0, 0,
                        parseInstant(text(n, "startedAt")), parseInstant(text(n, "completedAt")), null, text(n, "errorDetails")
                    ));
                }
            }
        }

        JsonNode cwRuns = getJson(cloudWatchBaseUrl + "/monitoring/runs?page=0&size=20");
        if (cwRuns != null && cwRuns.path("items").isArray()) {
            for (JsonNode n : cwRuns.path("items")) {
                scans.add(new S3ScanHistoryDto(
                    0L, textOr(n, "id", "CW-RUN"), "CLOUDWATCH", textOr(n, "runType", "ANOMALY_EVAL"),
                    "CloudWatch Metrics & Logs", textOr(n, "status", "COMPLETED"),
                    textOr(n, "dataSource", "SIMULATED"),
                    n.path("metricsEvaluated").asInt(0), n.path("anomaliesDetected").asInt(0), 0, 0,
                    parseInstant(text(n, "startedAt")), parseInstant(text(n, "completedAt")),
                    n.path("durationMs").isNumber() ? n.path("durationMs").asLong() : null, text(n, "errorMessage")
                ));
            }
        }

        scans.sort(Comparator.comparing(S3ScanHistoryDto::startedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return scans;
    }

    public CentralScanResultDto runModuleScan(String module) {
        Instant started = Instant.now();
        ModuleScanOutcome outcome = executeSingleModuleScan(module.toUpperCase(Locale.ROOT));
        Instant completed = Instant.now();
        auditLogRepository.save(new AuditLog("user", "CENTRAL_SCAN_" + module.toUpperCase(Locale.ROOT),
            module.toUpperCase(Locale.ROOT), null, outcome.status(), outcome.message()));
        return new CentralScanResultDto(
            outcome.status(), started, completed,
            Duration.between(started, completed).toMillis(), List.of(outcome)
        );
    }

    public CentralScanResultDto runAllScans() {
        Instant started = Instant.now();
        List<String> modules = List.of("S3", "EC2", "IAM", "CLOUDTRAIL", "CLOUDWATCH");
        List<CompletableFuture<ModuleScanOutcome>> futures = modules.stream()
            .map(m -> CompletableFuture.supplyAsync(() -> executeSingleModuleScan(m)))
            .toList();

        List<ModuleScanOutcome> results = futures.stream().map(CompletableFuture::join).toList();
        long succeeded = results.stream().filter(r -> "COMPLETED".equals(r.status())).count();
        String overall = succeeded == results.size() ? "COMPLETED" : (succeeded > 0 ? "PARTIAL_SUCCESS" : "FAILED");

        Instant completed = Instant.now();
        auditLogRepository.save(new AuditLog("user", "CENTRAL_SCAN_ALL", "ALL_MODULES", null,
            overall, "Succeeded " + succeeded + "/" + results.size() + " modules"));
        return new CentralScanResultDto(
            overall, started, completed,
            Duration.between(started, completed).toMillis(), results
        );
    }

    public boolean updateFindingStatus(String findingId, String status) {
        String normalized = status.toUpperCase(Locale.ROOT);
        // Check S3 first
        Optional<S3SecurityFinding> s3Opt = s3FindingRepository.findByFindingCode(findingId);
        if (s3Opt.isPresent()) {
            S3SecurityFinding f = s3Opt.get();
            f.setStatus(normalized);
            if ("RESOLVED".equals(normalized)) f.setResolvedAt(Instant.now());
            s3FindingRepository.save(f);
            return true;
        }
        if (findingId.startsWith("IAM-")) {
            String rawId = findingId.substring(4);
            patchJson(iamBaseUrl + "/findings/" + rawId + "/status", Map.of("status", normalized));
            return true;
        }
        if (findingId.startsWith("EC2-")) {
            String rawId = findingId.substring(4);
            putJson(ec2BaseUrl + "/findings/" + rawId + "/status", Map.of("status", normalized, "notes", "Updated from ADOUD Central Dashboard"));
            return true;
        }
        if (findingId.startsWith("CT-")) {
            String rawId = findingId.substring(3);
            patchJson(cloudTrailBaseUrl + "/findings/" + rawId + "/status", Map.of("status", normalized));
            return true;
        }
        return false;
    }

    private ModuleScanOutcome executeSingleModuleScan(String module) {
        Instant t0 = Instant.now();
        try {
            switch (module) {
                case "S3" -> {
                    var res = s3AuditService.scanAllBuckets();
                    return new ModuleScanOutcome("S3", "COMPLETED",
                        "Scanned " + res.bucketsScanned() + " bucket(s), " + res.findingsDetected() + " open finding(s).",
                        Duration.between(t0, Instant.now()).toMillis());
                }
                case "EC2" -> {
                    postJson(ec2BaseUrl + "/scan", Map.of("region", "us-east-1", "scanType", "FULL"));
                    return new ModuleScanOutcome("EC2", "COMPLETED", "EC2 resource scan completed.",
                        Duration.between(t0, Instant.now()).toMillis());
                }
                case "IAM" -> {
                    postJson(iamBaseUrl + "/scans", Map.of());
                    return new ModuleScanOutcome("IAM", "COMPLETED", "IAM permission audit completed.",
                        Duration.between(t0, Instant.now()).toMillis());
                }
                case "CLOUDTRAIL" -> {
                    postJson(cloudTrailBaseUrl + "/collection/start", Map.of());
                    return new ModuleScanOutcome("CLOUDTRAIL", "COMPLETED", "CloudTrail event collection completed.",
                        Duration.between(t0, Instant.now()).toMillis());
                }
                case "CLOUDWATCH" -> {
                    Instant to = Instant.now();
                    Instant from = to.minus(24, ChronoUnit.HOURS);
                    postJson(cloudWatchBaseUrl + "/anomalies/evaluate", Map.of("from", from.toString(), "to", to.toString()));
                    return new ModuleScanOutcome("CLOUDWATCH", "COMPLETED", "CloudWatch anomaly evaluation completed.",
                        Duration.between(t0, Instant.now()).toMillis());
                }
                default -> throw new IllegalArgumentException("Unknown module: " + module);
            }
        } catch (Exception ex) {
            log.warn("Central scan failed for module {}: {}", module, ex.getMessage());
            return new ModuleScanOutcome(module, "FAILED", ex.getMessage(),
                Duration.between(t0, Instant.now()).toMillis());
        }
    }

    private ServiceStatusDto probeS3() {
        String envId = environmentService.getActiveEnvironmentId();
        long buckets = s3BucketRepository.countByEnvironmentId(envId);
        long findings = s3FindingRepository.countByEnvironmentId(envId);
        long open = s3FindingRepository.countByEnvironmentIdAndStatus(envId, "OPEN");
        Instant lastScan = s3ScanRepository.findFirstByEnvironmentIdOrderByStartedAtDesc(envId).map(S3ScanHistory::getStartedAt).orElse(null);
        CloudConnection conn = connectionRepository.findByName("default-s3").orElse(null);

        String status = s3BucketProvider.isDemoMode() ? "SIMULATED"
            : (conn != null ? conn.getStatus() : "NOT_TESTED");
        String note = conn != null && conn.getLastError() != null ? conn.getLastError()
            : "S3 module active (" + s3BucketProvider.getDataSourceLabel() + ").";

        return new ServiceStatusDto("s3", "Amazon S3 Security Auditor",
            "Audits bucket public access, policies, ACLs, encryption, versioning, and logging.",
            status, true, buckets, findings, open, lastScan, "/s3", note);
    }

    private ServiceStatusDto probeEc2() {
        try {
            JsonNode dash = getJson(ec2BaseUrl + "/dashboard");
            JsonNode conn = getJson(ec2BaseUrl + "/connection/status");
            if (dash == null) throw new IllegalStateException("Empty EC2 response");
            boolean connected = conn != null && conn.path("connected").asBoolean(false);
            boolean demo = conn != null && conn.path("demoMode").asBoolean(false);
            String status = (s3BucketProvider.isDemoMode() || demo)
                ? "SIMULATED"
                : (connected ? "CONNECTED" : "NOT_CONNECTED");
            return new ServiceStatusDto("ec2", "Amazon EC2 Resource Intelligence",
                "Monitors EC2 instances, security groups, exposed ports, and utilization.",
                status, true,
                dash.path("totalInstances").asLong(0),
                dash.path("totalFindings").asLong(dash.path("openFindings").asLong(0)),
                dash.path("openFindings").asLong(0),
                parseInstant(text(dash, "lastScanTime")), "/ec2",
                connected ? "Connected to AWS EC2" : (demo ? "Running in EC2 Demo Mode" : "Backend online (AWS not connected)"));
        } catch (Exception ex) {
            return new ServiceStatusDto("ec2", "Amazon EC2 Resource Intelligence",
                "Monitors EC2 instances, security groups, exposed ports, and utilization.",
                "NOT_CONNECTED", false, null, null, null, null, "/ec2",
                "EC2 backend unreachable (" + ex.getMessage() + ")");
        }
    }

    private ServiceStatusDto probeIam() {
        try {
            JsonNode ov = unwrapData(getJson(iamBaseUrl + "/overview"));
            if (ov == null) throw new IllegalStateException("Empty IAM response");
            long identities = ov.path("totalUsers").asLong(0) + ov.path("totalRoles").asLong(0);
            long open = ov.path("openFindings").asLong(0);
            String mode = textOr(ov, "scanMode", "SIMULATED");
            String status = (s3BucketProvider.isDemoMode() || "SIMULATED".equalsIgnoreCase(mode)) ? "SIMULATED" : "CONNECTED";
            return new ServiceStatusDto("iam", "AWS IAM Permission Auditor",
                "Audits IAM users, roles, policies, MFA enforcement, and excessive permissions.",
                status, true, identities, ov.path("totalFindings").asLong(open), open,
                parseInstant(text(ov, "lastScanAt")), "/iam", "IAM Auditor active (" + mode + ")");
        } catch (Exception ex) {
            return new ServiceStatusDto("iam", "AWS IAM Permission Auditor",
                "Audits IAM users, roles, policies, MFA enforcement, and excessive permissions.",
                "NOT_CONNECTED", false, null, null, null, null, "/iam",
                "IAM backend unreachable (" + ex.getMessage() + ")");
        }
    }

    private ServiceStatusDto probeCloudTrail() {
        try {
            JsonNode rep = unwrapData(getJson(cloudTrailBaseUrl + "/reports/summary"));
            JsonNode st = unwrapData(getJson(cloudTrailBaseUrl + "/collection/status"));
            if (rep == null) throw new IllegalStateException("Empty CloudTrail response");
            long events = rep.path("totalEventsCollected").asLong(0);
            long totalFindings = rep.path("findingSummary").path("totalFindings").asLong(0);
            long openFindings = rep.path("findingSummary").path("byStatus").path("OPEN").asLong(0);
            String mode = st != null ? textOr(st, "mode", "LOCALSTACK") : "LOCALSTACK";
            String status = "UNCONFIGURED".equalsIgnoreCase(mode)
                ? "DEGRADED"
                : ((s3BucketProvider.isDemoMode() || "SIMULATED".equalsIgnoreCase(mode)) ? "SIMULATED" : "CONNECTED");
            return new ServiceStatusDto("cloudtrail", "AWS CloudTrail Activity Detector",
                "Analyzes API call trails to detect suspicious actions and unauthorized access.",
                status, true, events, totalFindings, openFindings,
                parseInstant(text(st, "lastSuccessfulRunAt")), "/cloudtrail", "CloudTrail active (" + mode + ")");
        } catch (Exception ex) {
            return new ServiceStatusDto("cloudtrail", "AWS CloudTrail Activity Detector",
                "Analyzes API call trails to detect suspicious actions and unauthorized access.",
                "NOT_CONNECTED", false, null, null, null, null, "/cloudtrail",
                "CloudTrail backend unreachable (" + ex.getMessage() + ")");
        }
    }

    private ServiceStatusDto probeCloudWatch() {
        try {
            JsonNode ov = getJson(cloudWatchBaseUrl + "/dashboard/overview");
            JsonNode health = getJson(cloudWatchBaseUrl + "/dashboard/health");
            if (ov == null) throw new IllegalStateException("Empty CloudWatch response");
            String ds = health != null ? textOr(health, "dataSource", "SIMULATED") : "SIMULATED";
            String status = (s3BucketProvider.isDemoMode() || "SIMULATED".equalsIgnoreCase(ds)) ? "SIMULATED" : "CONNECTED";
            long resources = ov.path("monitoredResources").asLong(ov.path("totalResources").asLong(0));
            long openAlerts = ov.path("openAlerts").asLong(0);
            long totalFindings = ov.path("openFindings").asLong(openAlerts);
            return new ServiceStatusDto("cloudwatch", "Amazon CloudWatch Monitoring",
                "Tracks metrics, logs, alarms, and threshold/statistical anomalies.",
                status, true, resources, totalFindings, openAlerts,
                parseInstant(text(ov, "lastSyncAt")), "/cloudwatch", "CloudWatch active (" + ds + ")");
        } catch (Exception ex) {
            return new ServiceStatusDto("cloudwatch", "Amazon CloudWatch Monitoring",
                "Tracks metrics, logs, alarms, and threshold/statistical anomalies.",
                "NOT_CONNECTED", false, null, null, null, null, "/cloudwatch",
                "CloudWatch backend unreachable (" + ex.getMessage() + ")");
        }
    }

    private List<UnifiedFindingDto> fetchIamFindings() {
        List<UnifiedFindingDto> list = new ArrayList<>();
        JsonNode data = unwrapData(getJson(iamBaseUrl + "/findings"));
        JsonNode items = data != null && data.isArray() ? data : (data != null ? data.path("items") : null);
        if (items != null && items.isArray()) {
            for (JsonNode n : items) {
                String title = text(n, "title");
                String desc = textOr(n, "description", title);
                var advice = recommendationService.resolveAdvice("IAM", title, desc);
                list.add(new UnifiedFindingDto(
                    "IAM-" + n.path("id").asText(), "IAM",
                    textOr(n, "resourceArn", text(n, "resourceName")),
                    textOr(n, "resourceName", text(n, "entityName")),
                    title, desc,
                    textOr(n, "severity", advice.severity()), textOr(n, "status", "OPEN"),
                    textOr(n, "recommendation", advice.recommendation()), advice.remediationSteps(),
                    parseInstant(text(n, "detectedAt")), parseInstant(text(n, "updatedAt")), null
                ));
            }
        }
        return list;
    }

    private List<UnifiedFindingDto> fetchEc2Findings() {
        List<UnifiedFindingDto> list = new ArrayList<>();
        JsonNode data = getJson(ec2BaseUrl + "/findings");
        if (data != null && data.isArray()) {
            for (JsonNode n : data) {
                String title = text(n, "title");
                String desc = textOr(n, "description", title);
                var advice = recommendationService.resolveAdvice("EC2", title, desc);
                list.add(new UnifiedFindingDto(
                    "EC2-" + n.path("id").asText(), "EC2",
                    textOr(n, "resourceId", text(n, "instanceId")),
                    textOr(n, "resourceName", textOr(n, "instanceId", "EC2 Resource")),
                    title, desc,
                    textOr(n, "severity", advice.severity()), textOr(n, "status", "OPEN"),
                    textOr(n, "recommendation", advice.recommendation()), advice.remediationSteps(),
                    parseInstant(text(n, "detectedAt")), parseInstant(text(n, "updatedAt")), null
                ));
            }
        }
        return list;
    }

    private List<UnifiedFindingDto> fetchCloudTrailFindings() {
        List<UnifiedFindingDto> list = new ArrayList<>();
        JsonNode data = unwrapData(getJson(cloudTrailBaseUrl + "/findings?page=0&size=50"));
        if (data != null) {
            JsonNode items = data.has("content") ? data.get("content") : data.path("items");
            if (items.isArray()) {
                for (JsonNode n : items) {
                    String title = text(n, "title");
                    String desc = textOr(n, "description", title);
                    var advice = recommendationService.resolveAdvice("CLOUDTRAIL", text(n, "ruleId"), desc);
                    list.add(new UnifiedFindingDto(
                        "CT-" + n.path("id").asText(), "CLOUDTRAIL",
                        textOr(n, "ruleId", "CLOUDTRAIL"),
                        textOr(n, "eventName", text(n, "ruleId")),
                        title, desc,
                        textOr(n, "severity", advice.severity()), textOr(n, "status", "OPEN"),
                        textOr(n, "recommendation", advice.recommendation()), advice.remediationSteps(),
                        parseInstant(text(n, "detectedAt")), parseInstant(text(n, "updatedAt")), null
                    ));
                }
            }
        }
        return list;
    }

    private List<UnifiedFindingDto> fetchCloudWatchFindings() {
        List<UnifiedFindingDto> list = new ArrayList<>();
        JsonNode data = getJson(cloudWatchBaseUrl + "/findings?page=0&size=50");
        if (data != null && data.path("items").isArray()) {
            for (JsonNode n : data.path("items")) {
                String title = text(n, "title");
                String desc = textOr(n, "description", title);
                var advice = recommendationService.resolveAdvice("CLOUDWATCH", title, desc);
                list.add(new UnifiedFindingDto(
                    "CW-" + textOr(n, "findingCode", text(n, "id")), "CLOUDWATCH",
                    textOr(n, "resourceId", "CloudWatch"),
                    textOr(n, "resourceName", textOr(n, "findingCode", "CloudWatch Metric")),
                    title, desc,
                    textOr(n, "severity", advice.severity()), textOr(n, "status", "OPEN"),
                    textOr(n, "recommendation", advice.recommendation()), advice.remediationSteps(),
                    parseInstant(text(n, "detectedAt")), parseInstant(text(n, "updatedAt")), null
                ));
            }
        }
        return list;
    }

    public Map<String, Object> verifyFinding(String id) {
        UnifiedFindingDto f = getAllFindings(null, null, null).stream()
            .filter(item -> item.findingId().equalsIgnoreCase(id)
                || (item.s3NumericId() != null && String.valueOf(item.s3NumericId()).equals(id)))
            .findFirst()
            .orElseThrow(() -> new com.adoud.exception.ResourceNotFoundException("Finding '" + id + "' not found."));

        if (f.s3NumericId() != null) {
            var s3Res = s3AuditService.verifyFix(f.s3NumericId());
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("verifiedResolved", s3Res.verifiedResolved());
            out.put("previousStatus", s3Res.previousStatus());
            out.put("currentStatus", s3Res.currentStatus());
            out.put("verifiedAt", s3Res.verifiedAt());
            out.put("reason", s3Res.reason());
            out.put("finding", s3Res.finding());
            return out;
        }

        boolean resolved = "RESOLVED".equalsIgnoreCase(f.status());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("verifiedResolved", resolved);
        out.put("previousStatus", f.status());
        out.put("currentStatus", f.status());
        out.put("verifiedAt", Instant.now());
        out.put("reason", resolved
            ? "Verified: " + f.moduleName() + " finding has been resolved."
            : "Fix not yet verified: " + f.moduleName() + " finding '" + f.title()
              + "' is still " + f.status() + ". Apply the remediation steps (or run /api/simulation/resolve) and re-check.");
        out.put("finding", f);
        return out;
    }

    private boolean matchesModule(String filter, String module) {
        return filter == null || filter.isBlank() || "ALL".equalsIgnoreCase(filter) || filter.equalsIgnoreCase(module);
    }

    private JsonNode getJson(String url) {
        try {
            ResponseEntity<String> resp = restTemplate.getForEntity(url, String.class);
            return resp.getBody() != null ? objectMapper.readTree(resp.getBody()) : null;
        } catch (Exception ex) {
            return null;
        }
    }

    private void postJson(String url, Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        restTemplate.postForEntity(url, new HttpEntity<>(body, headers), String.class);
    }

    private void patchJson(String url, Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        restTemplate.exchange(url, HttpMethod.PATCH, new HttpEntity<>(body, headers), String.class);
    }

    private void putJson(String url, Object body) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        restTemplate.put(url, new HttpEntity<>(body, headers));
    }

    private JsonNode unwrapData(JsonNode node) {
        if (node == null) return null;
        return node.has("data") ? node.get("data") : node;
    }

    private String text(JsonNode n, String field) {
        return n != null && n.hasNonNull(field) ? n.get(field).asText() : null;
    }

    private String textOr(JsonNode n, String field, String fallback) {
        String v = text(n, field);
        return (v != null && !v.isBlank()) ? v : fallback;
    }

    private Instant parseInstant(String iso) {
        if (iso == null || iso.isBlank()) return null;
        try { return Instant.parse(iso); } catch (Exception ex) { return null; }
    }
}
