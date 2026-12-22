package com.adoud.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "s3_security_findings",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_s3_findings_env_bucket_rule", columnNames = {"environment_id", "bucket_name", "rule_id"})
    },
    indexes = {
        @Index(name = "idx_s3_findings_env", columnList = "environment_id"),
        @Index(name = "idx_s3_findings_bucket", columnList = "bucket_name"),
        @Index(name = "idx_s3_findings_status", columnList = "status"),
        @Index(name = "idx_s3_findings_severity", columnList = "severity")
    }
)
public class S3SecurityFinding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "environment_id", nullable = false, length = 64)
    private String environmentId = "env-localstack";

    @Column(name = "finding_code", nullable = false, unique = true, length = 64)
    private String findingCode;

    @Column(name = "bucket_name", nullable = false, length = 255)
    private String bucketName;

    @Column(name = "rule_id", nullable = false, length = 60)
    private String ruleId;

    @Column(name = "check_category", nullable = false, length = 40)
    private String checkCategory;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(nullable = false, length = 20)
    private String severity;

    @Column(name = "severity_rule_basis", nullable = false, columnDefinition = "TEXT")
    private String severityRuleBasis;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String evidence;

    @Column(name = "risk_explanation", nullable = false, columnDefinition = "TEXT")
    private String riskExplanation;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String recommendation;

    @Column(name = "remediation_steps", nullable = false, columnDefinition = "TEXT")
    private String remediationSteps;

    @Column(name = "verification_guidance", nullable = false, columnDefinition = "TEXT")
    private String verificationGuidance;

    @Column(nullable = false, length = 20)
    private String status = "OPEN";

    @Column(name = "data_source", nullable = false, length = 30)
    private String dataSource = "LOCALSTACK";

    @Column(name = "detected_at", nullable = false)
    private Instant detectedAt;

    @Column(name = "last_verified_at")
    private Instant lastVerifiedAt;

    @Column(name = "last_verification_note", columnDefinition = "TEXT")
    private String lastVerificationNote;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scan_id")
    private S3ScanHistory scan;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.detectedAt == null) {
            this.detectedAt = now;
        }
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getEnvironmentId() { return environmentId; }
    public void setEnvironmentId(String environmentId) { this.environmentId = environmentId; }
    public String getFindingCode() { return findingCode; }
    public void setFindingCode(String findingCode) { this.findingCode = findingCode; }
    public String getBucketName() { return bucketName; }
    public void setBucketName(String bucketName) { this.bucketName = bucketName; }
    public String getRuleId() { return ruleId; }
    public void setRuleId(String ruleId) { this.ruleId = ruleId; }
    public String getCheckCategory() { return checkCategory; }
    public void setCheckCategory(String checkCategory) { this.checkCategory = checkCategory; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public String getSeverityRuleBasis() { return severityRuleBasis; }
    public void setSeverityRuleBasis(String severityRuleBasis) { this.severityRuleBasis = severityRuleBasis; }
    public String getEvidence() { return evidence; }
    public void setEvidence(String evidence) { this.evidence = evidence; }
    public String getRiskExplanation() { return riskExplanation; }
    public void setRiskExplanation(String riskExplanation) { this.riskExplanation = riskExplanation; }
    public String getRecommendation() { return recommendation; }
    public void setRecommendation(String recommendation) { this.recommendation = recommendation; }
    public String getRemediationSteps() { return remediationSteps; }
    public void setRemediationSteps(String remediationSteps) { this.remediationSteps = remediationSteps; }
    public String getVerificationGuidance() { return verificationGuidance; }
    public void setVerificationGuidance(String verificationGuidance) { this.verificationGuidance = verificationGuidance; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDataSource() { return dataSource; }
    public void setDataSource(String dataSource) { this.dataSource = dataSource; }
    public Instant getDetectedAt() { return detectedAt; }
    public void setDetectedAt(Instant detectedAt) { this.detectedAt = detectedAt; }
    public Instant getLastVerifiedAt() { return lastVerifiedAt; }
    public void setLastVerifiedAt(Instant lastVerifiedAt) { this.lastVerifiedAt = lastVerifiedAt; }
    public String getLastVerificationNote() { return lastVerificationNote; }
    public void setLastVerificationNote(String lastVerificationNote) { this.lastVerificationNote = lastVerificationNote; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
    public S3ScanHistory getScan() { return scan; }
    public void setScan(S3ScanHistory scan) { this.scan = scan; }
    public Instant getUpdatedAt() { return updatedAt; }
}
