package com.adoud.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "cloud_resources",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_cloud_resources_env_mod_res", columnNames = {"environment_id", "module_name", "resource_id"})
    },
    indexes = {
        @Index(name = "idx_cloud_resources_env", columnList = "environment_id"),
        @Index(name = "idx_cloud_resources_mod", columnList = "module_name")
    }
)
public class CloudResource {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "environment_id", nullable = false, length = 64)
    private String environmentId;

    @Column(name = "module_name", nullable = false, length = 30)
    private String moduleName;

    @Column(name = "resource_id", nullable = false, length = 255)
    private String resourceId;

    @Column(name = "resource_type", nullable = false, length = 60)
    private String resourceType;

    @Column(name = "resource_name", nullable = false, length = 255)
    private String resourceName;

    @Column(length = 50)
    private String region;

    @Column(name = "resource_status", nullable = false, length = 40)
    private String resourceStatus;

    @Column(columnDefinition = "TEXT")
    private String metadata;

    @Column(name = "last_scanned_at", nullable = false)
    private Instant lastScannedAt;

    public Long getId() { return id; }
    public String getEnvironmentId() { return environmentId; }
    public void setEnvironmentId(String environmentId) { this.environmentId = environmentId; }
    public String getModuleName() { return moduleName; }
    public void setModuleName(String moduleName) { this.moduleName = moduleName; }
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getResourceType() { return resourceType; }
    public void setResourceType(String resourceType) { this.resourceType = resourceType; }
    public String getResourceName() { return resourceName; }
    public void setResourceName(String resourceName) { this.resourceName = resourceName; }
    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public String getResourceStatus() { return resourceStatus; }
    public void setResourceStatus(String resourceStatus) { this.resourceStatus = resourceStatus; }
    public String getMetadata() { return metadata; }
    public void setMetadata(String metadata) { this.metadata = metadata; }
    public Instant getLastScannedAt() { return lastScannedAt; }
    public void setLastScannedAt(Instant lastScannedAt) { this.lastScannedAt = lastScannedAt; }
}
