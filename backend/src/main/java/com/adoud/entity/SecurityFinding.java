package com.adoud.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "security_findings", indexes = {
    @Index(name = "idx_security_findings_service", columnList = "service"),
    @Index(name = "idx_security_findings_severity", columnList = "severity"),
    @Index(name = "idx_security_findings_status", columnList = "status")
})
public class SecurityFinding {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "environment_id", nullable = false, length = 64)
    private String environmentId = "env-localstack";

    @Column(name = "finding_code", nullable = false, unique = true, length = 64)
    private String findingCode;

    @Column(nullable = false, length = 30)
    private String service;

    @Column(name = "resource_id", nullable = false, length = 255)
    private String resourceId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 20)
    private String severity;

    @Column(nullable = false, length = 20)
    private String status = "OPEN";

    @Column(name = "data_source", nullable = false, length = 30)
    private String dataSource = "LOCALSTACK";

    @Column(name = "detected_at", nullable = false)
    private Instant detectedAt;

    @Column(name = "last_verified_at")
    private Instant lastVerifiedAt;

    @Column(name = "source_finding_ref", length = 64)
    private String sourceFindingRef;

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
    public String getService() { return service; }
    public void setService(String service) { this.service = service; }
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDataSource() { return dataSource; }
    public void setDataSource(String dataSource) { this.dataSource = dataSource; }
    public Instant getDetectedAt() { return detectedAt; }
    public void setDetectedAt(Instant detectedAt) { this.detectedAt = detectedAt; }
    public Instant getLastVerifiedAt() { return lastVerifiedAt; }
    public void setLastVerifiedAt(Instant lastVerifiedAt) { this.lastVerifiedAt = lastVerifiedAt; }
    public String getSourceFindingRef() { return sourceFindingRef; }
    public void setSourceFindingRef(String sourceFindingRef) { this.sourceFindingRef = sourceFindingRef; }
    public Instant getUpdatedAt() { return updatedAt; }
}
