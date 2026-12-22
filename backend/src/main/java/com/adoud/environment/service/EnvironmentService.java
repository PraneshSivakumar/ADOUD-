package com.adoud.environment.service;

import com.adoud.config.AdoudS3Properties;
import com.adoud.entity.AuditLog;
import com.adoud.entity.CloudEnvironment;
import com.adoud.environment.dto.EnvironmentDto;
import com.adoud.exception.ResourceNotFoundException;
import com.adoud.repository.AuditLogRepository;
import com.adoud.repository.EnvironmentRepository;
import com.adoud.s3.scanner.DynamicS3ClientManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.auth.credentials.*;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sts.StsClient;
import software.amazon.awssdk.services.sts.model.GetCallerIdentityResponse;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

/**
 * Manages AWS and LocalStack environments, verifies real AWS identity via STS GetCallerIdentity,
 * verifies LocalStack endpoint reachability, and isolates active environment state.
 */
@Service
public class EnvironmentService {

    private static final Logger log = LoggerFactory.getLogger(EnvironmentService.class);

    public static final String ENV_LOCALSTACK = "env-localstack";
    public static final String ENV_AWS = "env-aws";

    private final EnvironmentRepository environmentRepository;
    private final DynamicS3ClientManager clientManager;
    private final AuditLogRepository auditLogRepository;
    private final AdoudS3Properties s3Properties;

    public EnvironmentService(
        EnvironmentRepository environmentRepository,
        DynamicS3ClientManager clientManager,
        AuditLogRepository auditLogRepository,
        AdoudS3Properties s3Properties
    ) {
        this.environmentRepository = environmentRepository;
        this.clientManager = clientManager;
        this.auditLogRepository = auditLogRepository;
        this.s3Properties = s3Properties;
    }

    @Transactional
    public List<EnvironmentDto> listEnvironments() {
        ensureDefaultEnvironments();
        return environmentRepository.findAll().stream().map(this::toDto).toList();
    }

    @Transactional
    public EnvironmentDto getActiveEnvironment() {
        ensureDefaultEnvironments();
        CloudEnvironment active = environmentRepository.findFirstByActiveTrue()
            .orElseGet(() -> environmentRepository.findByEnvironmentId(ENV_LOCALSTACK).orElseThrow());
        return toDto(active);
    }

    public String getActiveEnvironmentId() {
        return getActiveEnvironment().environmentId();
    }

    @Transactional
    public EnvironmentDto setActiveEnvironment(String environmentIdOrType) {
        ensureDefaultEnvironments();
        CloudEnvironment target = environmentRepository.findByEnvironmentId(environmentIdOrType)
            .or(() -> environmentRepository.findByEnvironmentType(environmentIdOrType.toUpperCase(Locale.ROOT)))
            .orElseThrow(() -> new ResourceNotFoundException("Environment '" + environmentIdOrType + "' not found."));

        for (CloudEnvironment env : environmentRepository.findAll()) {
            env.setActive(env.getEnvironmentId().equals(target.getEnvironmentId()));
            environmentRepository.save(env);
        }

        if ("LOCALSTACK".equalsIgnoreCase(target.getEnvironmentType())) {
            clientManager.switchToLocalStack(target.getEndpointUrl(), "test", "test", target.getAwsRegion());
        } else {
            clientManager.switchToAws(null, null, null, target.getAwsRegion());
        }

        auditLogRepository.save(new AuditLog("user", "SWITCH_ENVIRONMENT", "ENVIRONMENT",
            target.getEnvironmentId(), "SUCCESS", "Switched active environment to " + target.getEnvironmentType()));
        return toDto(target);
    }

    @Transactional
    public EnvironmentDto connectAws(String region, String accessKeyId, String secretAccessKey, String sessionToken) {
        ensureDefaultEnvironments();
        String resolvedRegion = (region == null || region.isBlank()) ? s3Properties.getRegion() : region.trim();
        CloudEnvironment awsEnv = environmentRepository.findByEnvironmentId(ENV_AWS).orElseThrow();
        awsEnv.setAwsRegion(resolvedRegion);
        awsEnv.setLastVerifiedAt(Instant.now());

        AwsCredentialsProvider creds;
        if (accessKeyId != null && !accessKeyId.isBlank() && secretAccessKey != null && !secretAccessKey.isBlank()) {
            creds = (sessionToken != null && !sessionToken.isBlank())
                ? StaticCredentialsProvider.create(AwsSessionCredentials.create(accessKeyId.trim(), secretAccessKey.trim(), sessionToken.trim()))
                : StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKeyId.trim(), secretAccessKey.trim()));
        } else {
            creds = DefaultCredentialsProvider.create();
        }

        try (StsClient sts = StsClient.builder()
            .region(Region.of(resolvedRegion))
            .credentialsProvider(creds)
            .httpClientBuilder(UrlConnectionHttpClient.builder().connectionTimeout(Duration.ofSeconds(5)).socketTimeout(Duration.ofSeconds(10)))
            .build()) {
            GetCallerIdentityResponse identity = sts.getCallerIdentity();
            awsEnv.setAwsAccountId(identity.account());
            awsEnv.setConnectionStatus("CONNECTED");
            awsEnv.setLastError(null);
            activateOnly(awsEnv);

            clientManager.switchToAws(accessKeyId, secretAccessKey, sessionToken, resolvedRegion);
            auditLogRepository.save(new AuditLog("user", "CONNECT_AWS", "ENVIRONMENT", ENV_AWS,
                "SUCCESS", "Verified AWS Account " + identity.account() + " in " + resolvedRegion));
        } catch (Exception ex) {
            String msg = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
            awsEnv.setConnectionStatus("ERROR");
            awsEnv.setLastError(msg);
            environmentRepository.save(awsEnv);
            auditLogRepository.save(new AuditLog("user", "CONNECT_AWS", "ENVIRONMENT", ENV_AWS, "FAILURE", msg));
            log.warn("AWS STS GetCallerIdentity failed: {}", msg);
        }

        return toDto(awsEnv);
    }

    @Transactional
    public EnvironmentDto connectLocalStack(String endpointUrl, String region) {
        ensureDefaultEnvironments();
        String resolvedEndpoint = (endpointUrl == null || endpointUrl.isBlank()) ? "http://localhost:4566" : endpointUrl.trim();
        String resolvedRegion = (region == null || region.isBlank()) ? "us-east-1" : region.trim();

        CloudEnvironment lsEnv = environmentRepository.findByEnvironmentId(ENV_LOCALSTACK).orElseThrow();
        lsEnv.setEndpointUrl(resolvedEndpoint);
        lsEnv.setAwsRegion(resolvedRegion);
        lsEnv.setAwsAccountId("000000000000");
        lsEnv.setLastVerifiedAt(Instant.now());

        clientManager.switchToLocalStack(resolvedEndpoint, "test", "test", resolvedRegion);
        try {
            clientManager.getClient().listBuckets();
            lsEnv.setConnectionStatus("CONNECTED");
            lsEnv.setLastError(null);
            activateOnly(lsEnv);
            auditLogRepository.save(new AuditLog("user", "CONNECT_LOCALSTACK", "ENVIRONMENT", ENV_LOCALSTACK,
                "SUCCESS", "Connected to LocalStack at " + resolvedEndpoint));
        } catch (Exception ex) {
            String msg = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
            lsEnv.setConnectionStatus("NOT_CONNECTED");
            lsEnv.setLastError(msg);
            environmentRepository.save(lsEnv);
            auditLogRepository.save(new AuditLog("user", "CONNECT_LOCALSTACK", "ENVIRONMENT", ENV_LOCALSTACK, "FAILURE", msg));
        }

        return toDto(lsEnv);
    }

    @Transactional(readOnly = true)
    public EnvironmentDto getStatus(String environmentId) {
        CloudEnvironment env = environmentRepository.findByEnvironmentId(environmentId)
            .orElseThrow(() -> new ResourceNotFoundException("Environment '" + environmentId + "' not found."));
        return toDto(env);
    }

    private void activateOnly(CloudEnvironment target) {
        for (CloudEnvironment env : environmentRepository.findAll()) {
            env.setActive(env.getEnvironmentId().equals(target.getEnvironmentId()));
            environmentRepository.save(env);
        }
        target.setActive(true);
        environmentRepository.save(target);
    }

    private void ensureDefaultEnvironments() {
        if (environmentRepository.findByEnvironmentId(ENV_LOCALSTACK).isEmpty()) {
            CloudEnvironment ls = new CloudEnvironment();
            ls.setEnvironmentId(ENV_LOCALSTACK);
            ls.setEnvironmentName("LocalStack (Virtual AWS)");
            ls.setEnvironmentType("LOCALSTACK");
            ls.setAwsAccountId("000000000000");
            ls.setAwsRegion(s3Properties.getRegion());
            ls.setEndpointUrl(s3Properties.getEndpointUrl());
            ls.setConnectionStatus("NOT_CONNECTED");
            ls.setActive(!"aws".equalsIgnoreCase(s3Properties.getMode()));
            environmentRepository.save(ls);
        }
        if (environmentRepository.findByEnvironmentId(ENV_AWS).isEmpty()) {
            CloudEnvironment aws = new CloudEnvironment();
            aws.setEnvironmentId(ENV_AWS);
            aws.setEnvironmentName("Real AWS Account");
            aws.setEnvironmentType("AWS");
            aws.setAwsRegion(s3Properties.getRegion());
            aws.setConnectionStatus("NOT_CONNECTED");
            aws.setActive("aws".equalsIgnoreCase(s3Properties.getMode()));
            environmentRepository.save(aws);
        }
    }

    public EnvironmentDto toDto(CloudEnvironment e) {
        return new EnvironmentDto(
            e.getEnvironmentId(), e.getEnvironmentName(), e.getEnvironmentType(),
            e.getAwsAccountId(), e.getAwsRegion(), e.getEndpointUrl(),
            e.getConnectionStatus(), e.getLastError(), e.isActive(), e.getLastVerifiedAt()
        );
    }
}
