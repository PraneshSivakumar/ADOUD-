package com.adoud.recommendation;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Persists detected security issues and their generated recommendations
 * across all five ADOUD modules in Supabase/PostgreSQL.
 */
@Entity
@Table(name = "security_recommendations", indexes = {
    @Index(name = "idx_sec_rec_module", columnList = "module_name"),
    @Index(name = "idx_sec_rec_severity", columnList = "severity"),
    @Index(name = "idx_sec_rec_status", columnList = "status")
})
public class SecurityRecommendation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rule_id", length = 60)
    private String ruleId;

    @Column(name = "module_name", nullable = false, length = 30)
    private String moduleName;

    @Column(name = "resource_id", length = 255)
    private String resourceId;

    @Column(name = "issue_type", length = 100)
    private String issueType;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "issue_description", columnDefinition = "TEXT")
    private String issueDescription;

    @Column(name = "severity", length = 20)
    private String severity = "MEDIUM";

    @Column(name = "recommendation", nullable = false, columnDefinition = "TEXT")
    private String recommendation;

    @Column(name = "remediation_steps", nullable = false, columnDefinition = "TEXT")
    private String remediationSteps;

    @Column(name = "status", length = 20)
    private String status = "OPEN";

    @Column(name = "detected_at")
    private Instant detectedAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "created_at")
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.detectedAt == null) this.detectedAt = now;
        if (this.createdAt == null) this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getRuleId() { return ruleId; }
    public void setRuleId(String ruleId) { this.ruleId = ruleId; }
    public String getModuleName() { return moduleName; }
    public void setModuleName(String moduleName) { this.moduleName = moduleName; }
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getIssueType() { return issueType; }
    public void setIssueType(String issueType) { this.issueType = issueType; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getIssueDescription() { return issueDescription; }
    public void setIssueDescription(String issueDescription) { this.issueDescription = issueDescription; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public String getRecommendation() { return recommendation; }
    public void setRecommendation(String recommendation) { this.recommendation = recommendation; }
    public String getRemediationSteps() { return remediationSteps; }
    public void setRemediationSteps(String remediationSteps) { this.remediationSteps = remediationSteps; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getDetectedAt() { return detectedAt; }
    public void setDetectedAt(Instant detectedAt) { this.detectedAt = detectedAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
