package com.adoud.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "s3_buckets",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_s3_buckets_env_name", columnNames = {"environment_id", "bucket_name"})
    },
    indexes = {
        @Index(name = "idx_s3_buckets_env", columnList = "environment_id"),
        @Index(name = "idx_s3_buckets_security_status", columnList = "security_status"),
        @Index(name = "idx_s3_buckets_data_source", columnList = "data_source")
    }
)
public class S3Bucket {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "environment_id", nullable = false, length = 64)
    private String environmentId = "env-localstack";

    @Column(name = "bucket_name", nullable = false, length = 255)
    private String bucketName;

    @Column(length = 50)
    private String region;

    @Column(name = "creation_date")
    private Instant creationDate;

    @Column(name = "public_access_status", nullable = false, length = 40)
    private String publicAccessStatus = "UNKNOWN";

    @Column(name = "encryption_status", nullable = false, length = 40)
    private String encryptionStatus = "UNKNOWN";

    @Column(name = "encryption_type", length = 60)
    private String encryptionType;

    @Column(name = "versioning_status", nullable = false, length = 40)
    private String versioningStatus = "UNKNOWN";

    @Column(name = "logging_status", nullable = false, length = 40)
    private String loggingStatus = "UNKNOWN";

    @Column(name = "logging_target_bucket", length = 255)
    private String loggingTargetBucket;

    @Column(name = "logging_target_prefix", length = 255)
    private String loggingTargetPrefix;

    @Column(name = "security_status", nullable = false, length = 30)
    private String securityStatus = "UNKNOWN";

    @Column(name = "risk_score", nullable = false)
    private int riskScore = 0;

    @Column(name = "block_public_acls")
    private Boolean blockPublicAcls;

    @Column(name = "ignore_public_acls")
    private Boolean ignorePublicAcls;

    @Column(name = "block_public_policy")
    private Boolean blockPublicPolicy;

    @Column(name = "restrict_public_buckets")
    private Boolean restrictPublicBuckets;

    @Column(name = "pab_state", nullable = false, length = 40)
    private String pabState = "UNKNOWN";

    @Column(name = "policy_state", nullable = false, length = 40)
    private String policyState = "UNKNOWN";

    @Column(name = "policy_json", columnDefinition = "TEXT")
    private String policyJson;

    @Column(name = "acl_state", nullable = false, length = 40)
    private String aclState = "UNKNOWN";

    @Column(name = "acl_summary_json", columnDefinition = "TEXT")
    private String aclSummaryJson;

    @Column(name = "ownership_controls", length = 60)
    private String ownershipControls;

    @Column(name = "data_source", nullable = false, length = 30)
    private String dataSource = "LOCALSTACK";

    @Column(name = "last_scanned_at")
    private Instant lastScannedAt;

    @Column(name = "last_scan_error", columnDefinition = "TEXT")
    private String lastScanError;

    @Column(name = "open_findings_count", nullable = false)
    private int openFindingsCount = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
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
    public String getBucketName() { return bucketName; }
    public void setBucketName(String bucketName) { this.bucketName = bucketName; }
    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public Instant getCreationDate() { return creationDate; }
    public void setCreationDate(Instant creationDate) { this.creationDate = creationDate; }
    public String getPublicAccessStatus() { return publicAccessStatus; }
    public void setPublicAccessStatus(String publicAccessStatus) { this.publicAccessStatus = publicAccessStatus; }
    public String getEncryptionStatus() { return encryptionStatus; }
    public void setEncryptionStatus(String encryptionStatus) { this.encryptionStatus = encryptionStatus; }
    public String getEncryptionType() { return encryptionType; }
    public void setEncryptionType(String encryptionType) { this.encryptionType = encryptionType; }
    public String getVersioningStatus() { return versioningStatus; }
    public void setVersioningStatus(String versioningStatus) { this.versioningStatus = versioningStatus; }
    public String getLoggingStatus() { return loggingStatus; }
    public void setLoggingStatus(String loggingStatus) { this.loggingStatus = loggingStatus; }
    public String getLoggingTargetBucket() { return loggingTargetBucket; }
    public void setLoggingTargetBucket(String loggingTargetBucket) { this.loggingTargetBucket = loggingTargetBucket; }
    public String getLoggingTargetPrefix() { return loggingTargetPrefix; }
    public void setLoggingTargetPrefix(String loggingTargetPrefix) { this.loggingTargetPrefix = loggingTargetPrefix; }
    public String getSecurityStatus() { return securityStatus; }
    public void setSecurityStatus(String securityStatus) { this.securityStatus = securityStatus; }
    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }
    public Boolean getBlockPublicAcls() { return blockPublicAcls; }
    public void setBlockPublicAcls(Boolean blockPublicAcls) { this.blockPublicAcls = blockPublicAcls; }
    public Boolean getIgnorePublicAcls() { return ignorePublicAcls; }
    public void setIgnorePublicAcls(Boolean ignorePublicAcls) { this.ignorePublicAcls = ignorePublicAcls; }
    public Boolean getBlockPublicPolicy() { return blockPublicPolicy; }
    public void setBlockPublicPolicy(Boolean blockPublicPolicy) { this.blockPublicPolicy = blockPublicPolicy; }
    public Boolean getRestrictPublicBuckets() { return restrictPublicBuckets; }
    public void setRestrictPublicBuckets(Boolean restrictPublicBuckets) { this.restrictPublicBuckets = restrictPublicBuckets; }
    public String getPabState() { return pabState; }
    public void setPabState(String pabState) { this.pabState = pabState; }
    public String getPolicyState() { return policyState; }
    public void setPolicyState(String policyState) { this.policyState = policyState; }
    public String getPolicyJson() { return policyJson; }
    public void setPolicyJson(String policyJson) { this.policyJson = policyJson; }
    public String getAclState() { return aclState; }
    public void setAclState(String aclState) { this.aclState = aclState; }
    public String getAclSummaryJson() { return aclSummaryJson; }
    public void setAclSummaryJson(String aclSummaryJson) { this.aclSummaryJson = aclSummaryJson; }
    public String getOwnershipControls() { return ownershipControls; }
    public void setOwnershipControls(String ownershipControls) { this.ownershipControls = ownershipControls; }
    public String getDataSource() { return dataSource; }
    public void setDataSource(String dataSource) { this.dataSource = dataSource; }
    public Instant getLastScannedAt() { return lastScannedAt; }
    public void setLastScannedAt(Instant lastScannedAt) { this.lastScannedAt = lastScannedAt; }
    public String getLastScanError() { return lastScanError; }
    public void setLastScanError(String lastScanError) { this.lastScanError = lastScanError; }
    public int getOpenFindingsCount() { return openFindingsCount; }
    public void setOpenFindingsCount(int openFindingsCount) { this.openFindingsCount = openFindingsCount; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
