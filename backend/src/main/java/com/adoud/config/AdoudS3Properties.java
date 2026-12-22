package com.adoud.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "adoud.s3")
public class AdoudS3Properties {

    /**
     * localstack | aws | demo
     * Default: localstack (connects to real AWS SDK v2 endpoint).
     * demo is strictly opt-in simulated mode and always labelled in UI/API.
     */
    private String mode = "localstack";
    private String region = "us-east-1";
    private String endpointUrl = "http://localhost:4566";
    private int timeoutSeconds = 15;
    private int maxRetries = 2;
    private boolean pathStyleAccess = true;

    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }
    public String getEndpointUrl() { return endpointUrl; }
    public void setEndpointUrl(String endpointUrl) { this.endpointUrl = endpointUrl; }
    public int getTimeoutSeconds() { return timeoutSeconds; }
    public void setTimeoutSeconds(int timeoutSeconds) { this.timeoutSeconds = timeoutSeconds; }
    public int getMaxRetries() { return maxRetries; }
    public void setMaxRetries(int maxRetries) { this.maxRetries = maxRetries; }
    public boolean isPathStyleAccess() { return pathStyleAccess; }
    public void setPathStyleAccess(boolean pathStyleAccess) { this.pathStyleAccess = pathStyleAccess; }

    public String getDataSourceLabel() {
        if ("aws".equalsIgnoreCase(mode)) {
            return "AWS_LIVE";
        }
        if ("demo".equalsIgnoreCase(mode)) {
            return "DEMO_SIMULATED";
        }
        return "LOCALSTACK";
    }

    public boolean isDemoMode() {
        return "demo".equalsIgnoreCase(mode);
    }
}
