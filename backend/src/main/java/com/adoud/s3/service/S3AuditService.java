package com.adoud.s3.service;

import com.adoud.config.AdoudS3Properties;
import com.adoud.dto.PageResponse;
import com.adoud.entity.*;
import com.adoud.environment.service.EnvironmentService;
import com.adoud.exception.ResourceNotFoundException;
import com.adoud.exception.S3AuditException;
import com.adoud.repository.*;
import com.adoud.s3.dto.*;
import com.adoud.s3.rules.RuleEvaluationResult;
import com.adoud.s3.rules.S3SecurityRule;
import com.adoud.s3.scanner.BucketInspectionResult;
import com.adoud.s3.scanner.ConfigState;
import com.adoud.s3.scanner.DemoSimulatedBucketProvider;
import com.adoud.s3.scanner.S3BucketProvider;
import com.adoud.s3.scanner.S3BucketProvider.BucketBasicInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.criteria.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.s3.model.S3Exception;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class S3AuditService {

    private static final Logger log = LoggerFactory.getLogger(S3AuditService.class);
    private static final Pattern VALID_BUCKET_NAME = Pattern.compile("^[a-z0-9][a-z0-9.-]{1,61}[a-z0-9]$");

    private final S3BucketProvider bucketProvider;
    private final List<S3SecurityRule> securityRules;
    private final S3BucketRepository bucketRepository;
    private final S3SecurityFindingRepository findingRepository;
    private final SecurityFindingRepository unifiedFindingRepository;
    private final S3ScanHistoryRepository scanHistoryRepository;
    private final CloudConnectionRepository connectionRepository;
    private final AuditLogRepository auditLogRepository;
    private final AdoudS3Properties properties;
    private final ObjectMapper objectMapper;
    private final EnvironmentService environmentService;
    private final CloudResourceRepository cloudResourceRepository;

    public S3AuditService(
        S3BucketProvider bucketProvider,
        List<S3SecurityRule> securityRules,
        S3BucketRepository bucketRepository,
        S3SecurityFindingRepository findingRepository,
        SecurityFindingRepository unifiedFindingRepository,
        S3ScanHistoryRepository scanHistoryRepository,
        CloudConnectionRepository connectionRepository,
        AuditLogRepository auditLogRepository,
        AdoudS3Properties properties,
        ObjectMapper objectMapper,
        EnvironmentService environmentService,
        CloudResourceRepository cloudResourceRepository
    ) {
        this.bucketProvider = bucketProvider;
        this.securityRules = securityRules;
        this.bucketRepository = bucketRepository;
        this.findingRepository = findingRepository;
        this.unifiedFindingRepository = unifiedFindingRepository;
        this.scanHistoryRepository = scanHistoryRepository;
        this.connectionRepository = connectionRepository;
        this.auditLogRepository = auditLogRepository;
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.environmentService = environmentService;
        this.cloudResourceRepository = cloudResourceRepository;
    }

    @Transactional
    public S3OverviewDto getOverview() {
        String envId = environmentService.getActiveEnvironmentId();
        long total = bucketRepository.countByEnvironmentId(envId);
        long secure = bucketRepository.countByEnvironmentIdAndSecurityStatus(envId, "SECURE");
        long publicRisk = bucketRepository.countByEnvironmentIdAndPublicAccessStatus(envId, "POTENTIALLY_PUBLIC");
        long encryptionIssues = bucketRepository.countByEnvironmentIdAndEncryptionStatusIn(envId, List.of("NOT_CONFIGURED"));
        long versioningDisabled = bucketRepository.countByEnvironmentIdAndVersioningStatusIn(envId, List.of("NOT_CONFIGURED", "Suspended"));
        long loggingDisabled = bucketRepository.countByEnvironmentIdAndLoggingStatusIn(envId, List.of("NOT_CONFIGURED"));
        long openFindings = findingRepository.countByEnvironmentIdAndStatus(envId, "OPEN");
        long resolvedFindings = findingRepository.countByEnvironmentIdAndStatus(envId, "RESOLVED");
        Instant latestScan = scanHistoryRepository.findFirstByEnvironmentIdOrderByStartedAtDesc(envId)
            .map(S3ScanHistory::getStartedAt)
            .orElse(null);

        CloudConnection conn = connectionRepository.findByName("default-s3").orElse(null);
        String connStatus = conn != null ? conn.getStatus() : (bucketProvider.isDemoMode() ? "DEMO_READY" : "NOT_TESTED");
        String connMsg = conn != null && conn.getLastError() != null ? conn.getLastError()
            : (bucketProvider.isDemoMode() ? "Running in opt-in DEMO_SIMULATED mode. No live AWS calls." : null);

        return new S3OverviewDto(
            total, secure, publicRisk, encryptionIssues, versioningDisabled, loggingDisabled,
            openFindings, resolvedFindings, latestScan,
            bucketProvider.getDataSourceLabel(), bucketProvider.isDemoMode(), connStatus, connMsg
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<S3BucketSummaryDto> listBuckets(
        String search,
        String securityStatus,
        String encryptionStatus,
        String versioningStatus,
        String loggingStatus,
        String sortBy,
        String sortDir,
        int page,
        int size
    ) {
        String safeSort = switch (sortBy == null ? "bucketName" : sortBy) {
            case "region", "creationDate", "securityStatus", "riskScore", "openFindingsCount", "lastScannedAt" -> sortBy;
            default -> "bucketName";
        };
        Sort.Direction dir = "desc".equalsIgnoreCase(sortDir) ? Sort.Direction.DESC : Sort.Direction.ASC;
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)), Sort.by(dir, safeSort));

        String envId = environmentService.getActiveEnvironmentId();
        Specification<S3Bucket> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("environmentId"), envId));
            if (search != null && !search.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("bucketName")), "%" + search.trim().toLowerCase(Locale.ROOT) + "%"));
            }
            if (securityStatus != null && !securityStatus.isBlank() && !"ALL".equalsIgnoreCase(securityStatus)) {
                predicates.add(cb.equal(cb.upper(root.get("securityStatus")), securityStatus.trim().toUpperCase(Locale.ROOT)));
            }
            if (encryptionStatus != null && !encryptionStatus.isBlank() && !"ALL".equalsIgnoreCase(encryptionStatus)) {
                predicates.add(cb.equal(cb.upper(root.get("encryptionStatus")), encryptionStatus.trim().toUpperCase(Locale.ROOT)));
            }
            if (versioningStatus != null && !versioningStatus.isBlank() && !"ALL".equalsIgnoreCase(versioningStatus)) {
                predicates.add(cb.equal(cb.upper(root.get("versioningStatus")), versioningStatus.trim().toUpperCase(Locale.ROOT)));
            }
            if (loggingStatus != null && !loggingStatus.isBlank() && !"ALL".equalsIgnoreCase(loggingStatus)) {
                predicates.add(cb.equal(cb.upper(root.get("loggingStatus")), loggingStatus.trim().toUpperCase(Locale.ROOT)));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<S3Bucket> result = bucketRepository.findAll(spec, pageable);
        List<S3BucketSummaryDto> items = result.getContent().stream().map(this::toSummaryDto).toList();
        return new PageResponse<>(items, result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Transactional
    public S3BucketDetailDto getBucketDetail(String bucketName) {
        validateBucketName(bucketName);
        String envId = environmentService.getActiveEnvironmentId();
        S3Bucket bucket = bucketRepository.findByEnvironmentIdAndBucketName(envId, bucketName)
            .orElseThrow(() -> new ResourceNotFoundException("S3 bucket '" + bucketName + "' not found in scan inventory for active environment. Run a scan first."));
        List<S3FindingDto> findings = findingRepository.findByEnvironmentIdAndBucketNameOrderByDetectedAtDesc(envId, bucketName)
            .stream().map(this::toFindingDto).toList();
        List<S3ScanHistoryDto> history = scanHistoryRepository.findTop20ByEnvironmentIdAndTargetBucketOrderByStartedAtDesc(envId, bucketName)
            .stream().map(this::toScanHistoryDto).toList();
        return toDetailDto(bucket, findings, history);
    }

    @Transactional(noRollbackFor = S3AuditException.class)
    public S3ScanHistoryDto scanAllBuckets() {
        String envId = environmentService.getActiveEnvironmentId();
        Instant startedAt = Instant.now();
        S3ScanHistory scan = new S3ScanHistory();
        scan.setEnvironmentId(envId);
        scan.setScanCode("SCAN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        scan.setScanType("FULL");
        scan.setStatus("RUNNING");
        scan.setDataSource(bucketProvider.getDataSourceLabel());
        scan.setStartedAt(startedAt);
        scan = scanHistoryRepository.save(scan);

        int scanned = 0;
        int totalOpenDetected = 0;
        int newFindings = 0;
        int resolvedFindings = 0;
        List<String> bucketErrors = new ArrayList<>();

        try {
            List<BucketBasicInfo> listed = bucketProvider.listBuckets();
            updateConnectionStatus("CONNECTED", null);

            for (BucketBasicInfo info : listed) {
                try {
                    BucketScanOutcome outcome = inspectPersistAndEvaluate(info.name(), info.creationDate(), scan);
                    scanned++;
                    totalOpenDetected += outcome.openFindings();
                    newFindings += outcome.newFindings();
                    resolvedFindings += outcome.resolvedFindings();
                } catch (Exception ex) {
                    log.warn("Failed scanning bucket {}: {}", info.name(), ex.getMessage());
                    bucketErrors.add(info.name() + ": " + ex.getMessage());
                }
            }

            scan.setBucketsScanned(scanned);
            scan.setFindingsDetected(totalOpenDetected);
            scan.setNewFindingsCount(newFindings);
            scan.setResolvedFindingsCount(resolvedFindings);
            scan.setStatus(bucketErrors.isEmpty() ? "COMPLETED" : "PARTIAL");
            if (!bucketErrors.isEmpty()) {
                scan.setErrorMessage(String.join(" | ", bucketErrors));
            }
            auditLogRepository.save(new AuditLog("user", "S3_SCAN_ALL", "S3", null,
                scan.getStatus(), "Scanned " + scanned + " bucket(s), open findings=" + totalOpenDetected));
        } catch (S3Exception | SdkClientException ex) {
            String message = extractFriendlyError(ex);
            scan.setStatus("FAILED");
            scan.setErrorMessage(message);
            updateConnectionStatus("DISCONNECTED", message);
            auditLogRepository.save(new AuditLog("user", "S3_SCAN_ALL", "S3", null, "FAILURE", message));
            completeScanTiming(scan, startedAt);
            scanHistoryRepository.save(scan);
            throw new S3AuditException("S3_CONNECTION_FAILED", message, HttpStatus.SERVICE_UNAVAILABLE.value(), ex);
        } catch (Exception ex) {
            scan.setStatus("FAILED");
            scan.setErrorMessage(ex.getMessage());
            completeScanTiming(scan, startedAt);
            scanHistoryRepository.save(scan);
            throw ex;
        }

        completeScanTiming(scan, startedAt);
        scan = scanHistoryRepository.save(scan);
        return toScanHistoryDto(scan);
    }

    @Transactional(noRollbackFor = S3AuditException.class)
    public S3ScanHistoryDto scanSingleBucket(String bucketName) {
        validateBucketName(bucketName);
        String envId = environmentService.getActiveEnvironmentId();
        Instant startedAt = Instant.now();
        S3ScanHistory scan = new S3ScanHistory();
        scan.setEnvironmentId(envId);
        scan.setScanCode("SCAN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        scan.setScanType("SINGLE_BUCKET");
        scan.setTargetBucket(bucketName);
        scan.setStatus("RUNNING");
        scan.setDataSource(bucketProvider.getDataSourceLabel());
        scan.setStartedAt(startedAt);
        scan = scanHistoryRepository.save(scan);

        try {
            Instant creationDate = bucketRepository.findByEnvironmentIdAndBucketName(envId, bucketName)
                .map(S3Bucket::getCreationDate).orElse(null);
            BucketScanOutcome outcome = inspectPersistAndEvaluate(bucketName, creationDate, scan);
            updateConnectionStatus("CONNECTED", null);

            scan.setBucketsScanned(1);
            scan.setFindingsDetected(outcome.openFindings());
            scan.setNewFindingsCount(outcome.newFindings());
            scan.setResolvedFindingsCount(outcome.resolvedFindings());
            scan.setStatus("COMPLETED");
            auditLogRepository.save(new AuditLog("user", "S3_SCAN_BUCKET", "S3_BUCKET", bucketName,
                "SUCCESS", "Open findings=" + outcome.openFindings() + ", resolved=" + outcome.resolvedFindings()));
        } catch (Exception ex) {
            String message = extractFriendlyError(ex);
            scan.setStatus("FAILED");
            scan.setErrorMessage(message);
            auditLogRepository.save(new AuditLog("user", "S3_SCAN_BUCKET", "S3_BUCKET", bucketName, "FAILURE", message));
            completeScanTiming(scan, startedAt);
            scanHistoryRepository.save(scan);
            if (ex instanceof S3Exception || ex instanceof SdkClientException) {
                updateConnectionStatus("DISCONNECTED", message);
                throw new S3AuditException("S3_SCAN_FAILED", message, HttpStatus.SERVICE_UNAVAILABLE.value(), ex);
            }
            if (ex instanceof IllegalArgumentException) {
                throw new ResourceNotFoundException(ex.getMessage());
            }
            throw ex;
        }

        completeScanTiming(scan, startedAt);
        scan = scanHistoryRepository.save(scan);
        return toScanHistoryDto(scan);
    }

    @Transactional(readOnly = true)
    public PageResponse<S3FindingDto> listFindings(
        String bucketName,
        String severity,
        String status,
        String checkCategory,
        String search,
        int page,
        int size
    ) {
        Pageable pageable = PageRequest.of(
            Math.max(0, page),
            Math.min(100, Math.max(1, size)),
            Sort.by(Sort.Direction.DESC, "detectedAt")
        );

        String envId = environmentService.getActiveEnvironmentId();
        Specification<S3SecurityFinding> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("environmentId"), envId));
            if (bucketName != null && !bucketName.isBlank()) {
                predicates.add(cb.equal(root.get("bucketName"), bucketName.trim()));
            }
            if (severity != null && !severity.isBlank() && !"ALL".equalsIgnoreCase(severity)) {
                predicates.add(cb.equal(cb.upper(root.get("severity")), severity.trim().toUpperCase(Locale.ROOT)));
            }
            if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
                predicates.add(cb.equal(cb.upper(root.get("status")), status.trim().toUpperCase(Locale.ROOT)));
            }
            if (checkCategory != null && !checkCategory.isBlank() && !"ALL".equalsIgnoreCase(checkCategory)) {
                predicates.add(cb.equal(cb.upper(root.get("checkCategory")), checkCategory.trim().toUpperCase(Locale.ROOT)));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                    cb.like(cb.lower(root.get("title")), pattern),
                    cb.like(cb.lower(root.get("bucketName")), pattern),
                    cb.like(cb.lower(root.get("findingCode")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<S3SecurityFinding> result = findingRepository.findAll(spec, pageable);
        return new PageResponse<>(
            result.getContent().stream().map(this::toFindingDto).toList(),
            result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages()
        );
    }

    @Transactional(readOnly = true)
    public S3FindingDto getFindingById(Long findingId) {
        S3SecurityFinding finding = findingRepository.findById(findingId)
            .orElseThrow(() -> new ResourceNotFoundException("Security finding with ID " + findingId + " not found."));
        return toFindingDto(finding);
    }

    /**
     * Re-fetches fresh S3 configuration for the finding's bucket and re-evaluates ONLY the
     * corresponding security rule. Never marks RESOLVED if the check is inconclusive or still triggered.
     */
    @Transactional
    public VerifyFixResponseDto verifyFix(Long findingId) {
        S3SecurityFinding finding = findingRepository.findById(findingId)
            .orElseThrow(() -> new ResourceNotFoundException("Security finding with ID " + findingId + " not found."));

        final String targetRuleId = finding.getRuleId();
        String previousStatus = finding.getStatus();
        Instant now = Instant.now();

        S3SecurityRule rule = securityRules.stream()
            .filter(r -> r.getRuleId().equalsIgnoreCase(targetRuleId))
            .findFirst()
            .orElseThrow(() -> new S3AuditException("RULE_NOT_FOUND",
                "No rule implementation found for " + targetRuleId, HttpStatus.INTERNAL_SERVER_ERROR.value()));

        String envId = finding.getEnvironmentId();
        S3ScanHistory scan = new S3ScanHistory();
        scan.setEnvironmentId(envId);
        scan.setScanCode("VER-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        scan.setScanType("VERIFY_FIX");
        scan.setTargetBucket(finding.getBucketName());
        scan.setStatus("RUNNING");
        scan.setDataSource(bucketProvider.getDataSourceLabel());
        scan.setStartedAt(now);
        scan = scanHistoryRepository.save(scan);

        BucketInspectionResult inspection;
        try {
            Instant creationDate = bucketRepository.findByEnvironmentIdAndBucketName(envId, finding.getBucketName())
                .map(S3Bucket::getCreationDate).orElse(null);
            inspection = bucketProvider.inspectBucket(finding.getBucketName(), creationDate);
            updateConnectionStatus("CONNECTED", null);
        } catch (Exception ex) {
            String reason = "Verification failed while querying S3: " + extractFriendlyError(ex);
            finding.setLastVerifiedAt(now);
            finding.setLastVerificationNote(reason);
            findingRepository.save(finding);

            scan.setStatus("FAILED");
            scan.setErrorMessage(reason);
            completeScanTiming(scan, now);
            scanHistoryRepository.save(scan);
            return new VerifyFixResponseDto(
                finding.getId(), finding.getFindingCode(), finding.getBucketName(), finding.getRuleId(),
                previousStatus, finding.getStatus(), false, true, reason, finding.getEvidence(), now,
                toFindingDto(finding)
            );
        }

        RuleEvaluationResult eval = rule.evaluate(inspection);
        finding.setLastVerifiedAt(now);

        boolean verifiedResolved = false;
        boolean inconclusive = false;
        String reason;

        if (eval.inconclusive()) {
            inconclusive = true;
            reason = "Unable to verify fix — configuration check returned inconclusive state. " + eval.passNote();
            finding.setLastVerificationNote(reason);
            // Keep existing status (never falsely mark resolved!)
        } else if (eval.triggered()) {
            finding.setStatus("OPEN");
            finding.setResolvedAt(null);
            finding.setSeverity(eval.severity().name());
            finding.setEvidence(eval.evidence());
            reason = "Issue is still present after re-inspection: " + eval.evidence();
            finding.setLastVerificationNote(reason);
        } else {
            verifiedResolved = true;
            finding.setStatus("RESOLVED");
            finding.setResolvedAt(now);
            reason = "Fix verified! " + eval.passNote();
            finding.setLastVerificationNote(reason);
        }

        finding = findingRepository.save(finding);
        syncUnifiedFinding(finding);

        // Update bucket summary metrics from fresh inspection
        persistBucketSnapshot(inspection);

        scan.setBucketsScanned(1);
        scan.setFindingsDetected(eval.triggered() ? 1 : 0);
        scan.setResolvedFindingsCount(verifiedResolved ? 1 : 0);
        scan.setStatus(inconclusive ? "PARTIAL" : "COMPLETED");
        completeScanTiming(scan, now);
        scanHistoryRepository.save(scan);

        auditLogRepository.save(new AuditLog("user", "S3_VERIFY_FIX", "S3_FINDING", finding.getFindingCode(),
            verifiedResolved ? "SUCCESS" : "STILL_OPEN", reason));

        return new VerifyFixResponseDto(
            finding.getId(), finding.getFindingCode(), finding.getBucketName(), finding.getRuleId(),
            previousStatus, finding.getStatus(), verifiedResolved, inconclusive, reason,
            eval.triggered() ? eval.evidence() : eval.passNote(), now, toFindingDto(finding)
        );
    }

    /**
     * Strictly DEMO-ONLY helper allowing a user running adoud.s3.mode=demo to simulate
     * applying a manual remediation before clicking "Verify Fix".
     * Rejected with 403 in localstack or aws mode so real resources are NEVER modified.
     */
    @Transactional
    public String simulateDemoRemediation(Long findingId) {
        if (!bucketProvider.isDemoMode() || !(bucketProvider instanceof DemoSimulatedBucketProvider demoProvider)) {
            throw new S3AuditException("NOT_ALLOWED_IN_LIVE_MODE",
                "Simulated remediation is only permitted when ADOUD runs in opt-in DEMO_SIMULATED mode (adoud.s3.mode=demo). "
                    + "ADOUD never modifies real AWS or LocalStack resources automatically.",
                HttpStatus.FORBIDDEN.value());
        }
        S3SecurityFinding finding = findingRepository.findById(findingId)
            .orElseThrow(() -> new ResourceNotFoundException("Finding " + findingId + " not found."));
        boolean ok = demoProvider.simulateFix(finding.getBucketName(), finding.getCheckCategory());
        if (!ok) {
            throw new ResourceNotFoundException("Could not simulate remediation for bucket " + finding.getBucketName());
        }
        auditLogRepository.save(new AuditLog("user", "DEMO_SIMULATE_FIX", "S3_BUCKET", finding.getBucketName(),
            "SUCCESS", "Simulated remediation for category " + finding.getCheckCategory() + " (DEMO ONLY)"));
        return "Simulated remediation applied in DEMO_SIMULATED store for " + finding.getBucketName()
            + " (" + finding.getCheckCategory() + "). Now click 'Verify Fix' to re-scan and verify.";
    }

    @Transactional
    public PageResponse<S3ScanHistoryDto> listScans(String bucketName, int page, int size) {
        String envId = environmentService.getActiveEnvironmentId();
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)));
        Page<S3ScanHistory> result = (bucketName != null && !bucketName.isBlank())
            ? scanHistoryRepository.findByEnvironmentIdAndTargetBucketOrderByStartedAtDesc(envId, bucketName.trim(), pageable)
            : scanHistoryRepository.findByEnvironmentIdOrderByStartedAtDesc(envId, pageable);
        return new PageResponse<>(
            result.getContent().stream().map(this::toScanHistoryDto).toList(),
            result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages()
        );
    }

    private record BucketScanOutcome(int openFindings, int newFindings, int resolvedFindings) {}

    private BucketScanOutcome inspectPersistAndEvaluate(String bucketName, Instant creationDate, S3ScanHistory scan) {
        String envId = scan.getEnvironmentId();
        BucketInspectionResult inspection = bucketProvider.inspectBucket(bucketName, creationDate);
        S3Bucket bucket = persistBucketSnapshot(envId, inspection);

        int newCount = 0;
        int resolvedCount = 0;
        int riskScore = 0;
        boolean hasInconclusive = false;
        Instant now = Instant.now();

        for (S3SecurityRule rule : securityRules) {
            RuleEvaluationResult eval = rule.evaluate(inspection);
            Optional<S3SecurityFinding> existingOpt = findingRepository.findByEnvironmentIdAndBucketNameAndRuleId(envId, bucketName, rule.getRuleId());

            if (eval.inconclusive()) {
                hasInconclusive = true;
                if (existingOpt.isPresent()) {
                    S3SecurityFinding existing = existingOpt.get();
                    existing.setLastVerifiedAt(now);
                    existing.setLastVerificationNote("Check inconclusive during scan: " + eval.passNote());
                    findingRepository.save(existing);
                }
                continue;
            }

            if (eval.triggered()) {
                riskScore += eval.severity().getRiskWeight();
                S3SecurityFinding f;
                if (existingOpt.isPresent()) {
                    f = existingOpt.get();
                    if ("RESOLVED".equalsIgnoreCase(f.getStatus())) {
                        newCount++;
                        f.setDetectedAt(now);
                        f.setResolvedAt(null);
                    }
                } else {
                    f = new S3SecurityFinding();
                    f.setEnvironmentId(envId);
                    f.setFindingCode("S3F-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
                    f.setBucketName(bucketName);
                    f.setRuleId(eval.ruleId());
                    f.setDetectedAt(now);
                    newCount++;
                }
                f.setCheckCategory(eval.checkCategory());
                f.setTitle(eval.title());
                f.setDescription(eval.description());
                f.setSeverity(eval.severity().name());
                f.setSeverityRuleBasis(eval.severityRuleBasis());
                f.setEvidence(eval.evidence());
                f.setRiskExplanation(eval.riskExplanation());
                f.setRecommendation(eval.recommendation());
                f.setRemediationSteps(eval.remediationSteps());
                f.setVerificationGuidance(eval.verificationGuidance());
                f.setStatus("OPEN");
                f.setDataSource(inspection.dataSource());
                f.setLastVerifiedAt(now);
                f.setLastVerificationNote("Detected during scan " + scan.getScanCode());
                f.setScan(scan);
                f = findingRepository.save(f);
                syncUnifiedFinding(f);
            } else if (existingOpt.isPresent()) {
                S3SecurityFinding existing = existingOpt.get();
                if (!"RESOLVED".equalsIgnoreCase(existing.getStatus())) {
                    existing.setStatus("RESOLVED");
                    existing.setResolvedAt(now);
                    existing.setLastVerifiedAt(now);
                    existing.setLastVerificationNote("Verified resolved during scan " + scan.getScanCode() + ": " + eval.passNote());
                    existing.setScan(scan);
                    existing = findingRepository.save(existing);
                    syncUnifiedFinding(existing);
                    resolvedCount++;
                }
            }
        }

        int openCount = (int) findingRepository.countByEnvironmentIdAndBucketNameAndStatus(envId, bucketName, "OPEN");
        bucket.setOpenFindingsCount(openCount);
        bucket.setRiskScore(Math.min(100, riskScore));
        if (openCount > 0) {
            bucket.setSecurityStatus("AT_RISK");
        } else if (hasInconclusive) {
            bucket.setSecurityStatus("NEEDS_REVIEW");
        } else {
            bucket.setSecurityStatus("SECURE");
        }
        bucket = bucketRepository.save(bucket);

        // Sync to shared cloud_resources table (environment-isolated)
        CloudResource cr = cloudResourceRepository
            .findByEnvironmentIdAndModuleNameAndResourceId(envId, "S3", bucketName)
            .orElseGet(CloudResource::new);
        cr.setEnvironmentId(envId);
        cr.setModuleName("S3");
        cr.setResourceId(bucketName);
        cr.setResourceType("S3_BUCKET");
        cr.setResourceName(bucketName);
        cr.setRegion(bucket.getRegion());
        cr.setResourceStatus(bucket.getSecurityStatus());
        cr.setLastScannedAt(now);
        cloudResourceRepository.save(cr);

        return new BucketScanOutcome(openCount, newCount, resolvedCount);
    }

    private S3Bucket persistBucketSnapshot(BucketInspectionResult inspection) {
        return persistBucketSnapshot(environmentService.getActiveEnvironmentId(), inspection);
    }

    private S3Bucket persistBucketSnapshot(String envId, BucketInspectionResult inspection) {
        S3Bucket bucket = bucketRepository.findByEnvironmentIdAndBucketName(envId, inspection.bucketName()).orElseGet(S3Bucket::new);
        bucket.setEnvironmentId(envId);
        bucket.setBucketName(inspection.bucketName());
        if (inspection.creationDate() != null) {
            bucket.setCreationDate(inspection.creationDate());
        }
        bucket.setDataSource(inspection.dataSource());
        bucket.setRegion(inspection.region().state() == ConfigState.AVAILABLE ? inspection.region().value() : "unknown");

        // Block Public Access
        bucket.setPabState(inspection.publicAccessBlock().state().name());
        if (inspection.publicAccessBlock().state() == ConfigState.AVAILABLE && inspection.publicAccessBlock().value() != null) {
            var pab = inspection.publicAccessBlock().value();
            bucket.setBlockPublicAcls(pab.blockPublicAcls());
            bucket.setIgnorePublicAcls(pab.ignorePublicAcls());
            bucket.setBlockPublicPolicy(pab.blockPublicPolicy());
            bucket.setRestrictPublicBuckets(pab.restrictPublicBuckets());
        } else {
            bucket.setBlockPublicAcls(null);
            bucket.setIgnorePublicAcls(null);
            bucket.setBlockPublicPolicy(null);
            bucket.setRestrictPublicBuckets(null);
        }

        // Policy
        bucket.setPolicyState(inspection.bucketPolicy().state().name());
        bucket.setPolicyJson(inspection.bucketPolicy().state() == ConfigState.AVAILABLE ? inspection.bucketPolicy().value() : null);

        // Ownership & ACL
        bucket.setOwnershipControls(inspection.ownershipControls().state() == ConfigState.AVAILABLE
            ? inspection.ownershipControls().value() : inspection.ownershipControls().state().name());
        bucket.setAclState(inspection.acl().state().name());
        if (inspection.acl().state() == ConfigState.AVAILABLE && inspection.acl().value() != null) {
            try {
                bucket.setAclSummaryJson(objectMapper.writeValueAsString(inspection.acl().value()));
            } catch (Exception ex) {
                bucket.setAclSummaryJson(null);
            }
        } else {
            bucket.setAclSummaryJson(null);
        }

        // Compute honest public access status from policy, ACL, and PAB
        bucket.setPublicAccessStatus(computePublicAccessStatus(inspection));

        // Encryption
        if (inspection.encryption().state() == ConfigState.AVAILABLE && inspection.encryption().value() != null) {
            bucket.setEncryptionStatus("ENABLED");
            bucket.setEncryptionType(inspection.encryption().value().sseAlgorithm());
        } else if (inspection.encryption().state() == ConfigState.NOT_CONFIGURED) {
            bucket.setEncryptionStatus("NOT_CONFIGURED");
            bucket.setEncryptionType(null);
        } else {
            bucket.setEncryptionStatus(inspection.encryption().state().name());
            bucket.setEncryptionType(null);
        }

        // Versioning
        if (inspection.versioning().state() == ConfigState.AVAILABLE && inspection.versioning().value() != null) {
            bucket.setVersioningStatus(inspection.versioning().value());
        } else {
            bucket.setVersioningStatus(inspection.versioning().state().name());
        }

        // Logging
        if (inspection.logging().state() == ConfigState.AVAILABLE && inspection.logging().value() != null) {
            bucket.setLoggingStatus("ENABLED");
            bucket.setLoggingTargetBucket(inspection.logging().value().targetBucket());
            bucket.setLoggingTargetPrefix(inspection.logging().value().targetPrefix());
        } else {
            bucket.setLoggingStatus(inspection.logging().state().name());
            bucket.setLoggingTargetBucket(null);
            bucket.setLoggingTargetPrefix(null);
        }

        bucket.setLastScannedAt(Instant.now());
        bucket.setLastScanError(null);
        return bucketRepository.save(bucket);
    }

    private String computePublicAccessStatus(BucketInspectionResult inspection) {
        boolean pabAllBlocked = inspection.publicAccessBlock().state() == ConfigState.AVAILABLE
            && inspection.publicAccessBlock().value() != null
            && inspection.publicAccessBlock().value().allBlocked();

        boolean aclHasPublic = inspection.acl().state() == ConfigState.AVAILABLE
            && inspection.acl().value() != null
            && inspection.acl().value().grants().stream().anyMatch(g ->
                g.granteeUri() != null && (
                    g.granteeUri().contains("AllUsers") || g.granteeUri().contains("AuthenticatedUsers")));

        boolean policyHasWildcardAllow = inspection.bucketPolicy().state() == ConfigState.AVAILABLE
            && inspection.bucketPolicy().value() != null
            && inspection.bucketPolicy().value().contains("\"Allow\"")
            && inspection.bucketPolicy().value().contains("\"*\"");

        if (aclHasPublic || policyHasWildcardAllow) {
            return "POTENTIALLY_PUBLIC";
        }
        if (pabAllBlocked) {
            return "BLOCKED";
        }
        if (inspection.publicAccessBlock().state() == ConfigState.NOT_CONFIGURED
            || inspection.publicAccessBlock().state() == ConfigState.AVAILABLE) {
            return "NOT_FULLY_BLOCKED";
        }
        return inspection.publicAccessBlock().state().name();
    }

    private void syncUnifiedFinding(S3SecurityFinding s3Finding) {
        SecurityFinding uf = unifiedFindingRepository.findBySourceFindingRef(s3Finding.getFindingCode())
            .orElseGet(SecurityFinding::new);
        uf.setEnvironmentId(s3Finding.getEnvironmentId());
        uf.setFindingCode(s3Finding.getFindingCode());
        uf.setService("S3");
        uf.setResourceId(s3Finding.getBucketName());
        uf.setTitle(s3Finding.getTitle());
        uf.setSeverity(s3Finding.getSeverity());
        uf.setStatus(s3Finding.getStatus());
        uf.setDataSource(s3Finding.getDataSource());
        uf.setDetectedAt(s3Finding.getDetectedAt());
        uf.setLastVerifiedAt(s3Finding.getLastVerifiedAt());
        uf.setSourceFindingRef(s3Finding.getFindingCode());
        unifiedFindingRepository.save(uf);
    }

    private void updateConnectionStatus(String status, String lastError) {
        CloudConnection conn = connectionRepository.findByName("default-s3").orElseGet(() -> {
            CloudConnection c = new CloudConnection();
            c.setName("default-s3");
            c.setProvider("AWS");
            return c;
        });
        conn.setMode(properties.getMode());
        conn.setRegion(properties.getRegion());
        conn.setEndpointUrl(properties.isDemoMode() ? null : ("aws".equalsIgnoreCase(properties.getMode()) ? null : properties.getEndpointUrl()));
        conn.setCredentialSource(properties.isDemoMode() ? "NONE_SIMULATED"
            : ("aws".equalsIgnoreCase(properties.getMode()) ? "DEFAULT_CHAIN" : "ENV_OR_LOCALSTACK_DEFAULT"));
        conn.setStatus(status);
        conn.setLastVerifiedAt(Instant.now());
        conn.setLastError(lastError);
        connectionRepository.save(conn);
    }

    private void completeScanTiming(S3ScanHistory scan, Instant startedAt) {
        Instant completed = Instant.now();
        scan.setCompletedAt(completed);
        scan.setDurationMs(Math.max(0L, Duration.between(startedAt, completed).toMillis()));
    }

    private void validateBucketName(String bucketName) {
        if (bucketName == null || bucketName.isBlank() || !VALID_BUCKET_NAME.matcher(bucketName.trim()).matches()) {
            throw new IllegalArgumentException("Invalid S3 bucket name: '" + bucketName + "'");
        }
    }

    private String extractFriendlyError(Exception ex) {
        if (ex instanceof S3Exception s3e && s3e.awsErrorDetails() != null) {
            return s3e.awsErrorDetails().errorCode() + ": " + s3e.awsErrorDetails().errorMessage();
        }
        return ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
    }

    public S3BucketSummaryDto toSummaryDto(S3Bucket b) {
        return new S3BucketSummaryDto(
            b.getId(), b.getBucketName(), b.getRegion(), b.getCreationDate(),
            b.getPublicAccessStatus(), b.getEncryptionStatus(), b.getEncryptionType(),
            b.getVersioningStatus(), b.getLoggingStatus(), b.getSecurityStatus(),
            b.getRiskScore(), b.getOpenFindingsCount(), b.getDataSource(),
            b.getLastScannedAt(), b.getLastScanError()
        );
    }

    public S3BucketDetailDto toDetailDto(S3Bucket b, List<S3FindingDto> findings, List<S3ScanHistoryDto> history) {
        return new S3BucketDetailDto(
            b.getId(), b.getBucketName(), b.getRegion(), b.getCreationDate(),
            b.getPublicAccessStatus(), b.getEncryptionStatus(), b.getEncryptionType(),
            b.getVersioningStatus(), b.getLoggingStatus(), b.getLoggingTargetBucket(),
            b.getLoggingTargetPrefix(), b.getSecurityStatus(), b.getRiskScore(),
            b.getBlockPublicAcls(), b.getIgnorePublicAcls(), b.getBlockPublicPolicy(),
            b.getRestrictPublicBuckets(), b.getPabState(), b.getPolicyState(), b.getPolicyJson(),
            b.getAclState(), b.getAclSummaryJson(), b.getOwnershipControls(),
            b.getDataSource(), b.getLastScannedAt(), b.getLastScanError(),
            b.getOpenFindingsCount(), findings, history
        );
    }

    public S3FindingDto toFindingDto(S3SecurityFinding f) {
        return new S3FindingDto(
            f.getId(), f.getFindingCode(), f.getBucketName(), f.getRuleId(), f.getCheckCategory(),
            f.getTitle(), f.getDescription(), f.getSeverity(), f.getSeverityRuleBasis(),
            f.getEvidence(), f.getRiskExplanation(), f.getRecommendation(), f.getRemediationSteps(),
            f.getVerificationGuidance(), f.getStatus(), f.getDataSource(),
            f.getDetectedAt(), f.getLastVerifiedAt(), f.getLastVerificationNote(), f.getResolvedAt()
        );
    }

    public S3ScanHistoryDto toScanHistoryDto(S3ScanHistory s) {
        return new S3ScanHistoryDto(
            s.getId(), s.getScanCode(), "S3", s.getScanType(), s.getTargetBucket(),
            s.getStatus(), s.getDataSource(), s.getBucketsScanned(), s.getFindingsDetected(),
            s.getNewFindingsCount(), s.getResolvedFindingsCount(),
            s.getStartedAt(), s.getCompletedAt(), s.getDurationMs(), s.getErrorMessage()
        );
    }
}
