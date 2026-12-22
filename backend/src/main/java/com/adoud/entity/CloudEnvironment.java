package com.adoud.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "environments", indexes = {
    @Index(name = "idx_environments_type", columnList = "environment_type"),
    @Index(name = "idx_environments_active", columnList = "is_active")
})
public class CloudEnvironment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "environment_id", nullable = false, unique = true, length = 64)
    private String environmentId;

    @Column(name = "environment_name", nullable = false, length = 100)
    private String environmentName;

    @Column(name = "environment_type", nullable = false, length = 20)
    private String environmentType; // AWS | LOCALSTACK

    @Column(name = "aws_account_id", length = 32)
    private String awsAccountId;

    @Column(name = "aws_region", nullable = false, length = 50)
    private String awsRegion = "us-east-1";

    @Column(name = "endpoint_url", length = 255)
    private String endpointUrl;

    @Column(name = "connection_status", nullable = false, length = 30)
    private String connectionStatus = "NOT_CONNECTED";

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    @Column(name = "is_active", nullable = false)
    private boolean active = false;

    @Column(name = "last_verified_at")
    private Instant lastVerifiedAt;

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
    public String getEnvironmentId() { return environmentId; }
    public void setEnvironmentId(String environmentId) { this.environmentId = environmentId; }
    public String getEnvironmentName() { return environmentName; }
    public void setEnvironmentName(String environmentName) { this.environmentName = environmentName; }
    public String getEnvironmentType() { return environmentType; }
    public void setEnvironmentType(String environmentType) { this.environmentType = environmentType; }
    public String getAwsAccountId() { return awsAccountId; }
    public void setAwsAccountId(String awsAccountId) { this.awsAccountId = awsAccountId; }
    public String getAwsRegion() { return awsRegion; }
    public void setAwsRegion(String awsRegion) { this.awsRegion = awsRegion; }
    public String getEndpointUrl() { return endpointUrl; }
    public void setEndpointUrl(String endpointUrl) { this.endpointUrl = endpointUrl; }
    public String getConnectionStatus() { return connectionStatus; }
    public void setConnectionStatus(String connectionStatus) { this.connectionStatus = connectionStatus; }
    public String getLastError() { return lastError; }
    public void setLastError(String lastError) { this.lastError = lastError; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getLastVerifiedAt() { return lastVerifiedAt; }
    public void setLastVerifiedAt(Instant lastVerifiedAt) { this.lastVerifiedAt = lastVerifiedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
