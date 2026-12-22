package com.adoud.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "s3_scan_history", indexes = {
    @Index(name = "idx_s3_scan_history_started_at", columnList = "started_at"),
    @Index(name = "idx_s3_scan_history_target_bucket", columnList = "target_bucket")
})
public class S3ScanHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "environment_id", nullable = false, length = 64)
    private String environmentId = "env-localstack";

    @Column(name = "scan_code", nullable = false, unique = true, length = 64)
    private String scanCode;

    @Column(name = "scan_type", nullable = false, length = 30)
    private String scanType;

    @Column(name = "target_bucket", length = 255)
    private String targetBucket;

    @Column(nullable = false, length = 30)
    private String status;

    @Column(name = "data_source", nullable = false, length = 30)
    private String dataSource = "LOCALSTACK";

    @Column(name = "buckets_scanned", nullable = false)
    private int bucketsScanned = 0;

    @Column(name = "findings_detected", nullable = false)
    private int findingsDetected = 0;

    @Column(name = "new_findings_count", nullable = false)
    private int newFindingsCount = 0;

    @Column(name = "resolved_findings_count", nullable = false)
    private int resolvedFindingsCount = 0;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "duration_ms")
    private Long durationMs;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "summary_json", columnDefinition = "TEXT")
    private String summaryJson;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getEnvironmentId() { return environmentId; }
    public void setEnvironmentId(String environmentId) { this.environmentId = environmentId; }
    public String getScanCode() { return scanCode; }
    public void setScanCode(String scanCode) { this.scanCode = scanCode; }
    public String getScanType() { return scanType; }
    public void setScanType(String scanType) { this.scanType = scanType; }
    public String getTargetBucket() { return targetBucket; }
    public void setTargetBucket(String targetBucket) { this.targetBucket = targetBucket; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getDataSource() { return dataSource; }
    public void setDataSource(String dataSource) { this.dataSource = dataSource; }
    public int getBucketsScanned() { return bucketsScanned; }
    public void setBucketsScanned(int bucketsScanned) { this.bucketsScanned = bucketsScanned; }
    public int getFindingsDetected() { return findingsDetected; }
    public void setFindingsDetected(int findingsDetected) { this.findingsDetected = findingsDetected; }
    public int getNewFindingsCount() { return newFindingsCount; }
    public void setNewFindingsCount(int newFindingsCount) { this.newFindingsCount = newFindingsCount; }
    public int getResolvedFindingsCount() { return resolvedFindingsCount; }
    public void setResolvedFindingsCount(int resolvedFindingsCount) { this.resolvedFindingsCount = resolvedFindingsCount; }
    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
    public Long getDurationMs() { return durationMs; }
    public void setDurationMs(Long durationMs) { this.durationMs = durationMs; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public String getSummaryJson() { return summaryJson; }
    public void setSummaryJson(String summaryJson) { this.summaryJson = summaryJson; }
}
