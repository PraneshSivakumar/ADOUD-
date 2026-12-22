package com.adoud.s3.scanner;

import com.adoud.config.AdoudS3Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.*;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.core.retry.RetryPolicy;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.S3Configuration;

import jakarta.annotation.PreDestroy;
import java.net.URI;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Manages the active AWS SDK v2 S3Client in memory so users can sign in
 * dynamically via the Login page using either Real AWS credentials or
 * LocalStack (defaulting to test/test when no LocalStack ID is provided).
 * Raw secret keys are NEVER persisted to the database or returned by APIs.
 */
@Component
public class DynamicS3ClientManager {

    private static final Logger log = LoggerFactory.getLogger(DynamicS3ClientManager.class);

    public record SessionInfo(
        boolean authenticated,
        String mode,            // localstack | aws | demo
        String region,
        String endpointUrl,
        String maskedAccessKeyId,
        String dataSourceLabel
    ) {}

    private final AdoudS3Properties properties;
    private final AtomicReference<S3Client> activeClient = new AtomicReference<>();
    private final AtomicReference<SessionInfo> sessionInfo = new AtomicReference<>();

    public DynamicS3ClientManager(
        AdoudS3Properties properties,
        @Autowired(required = false) S3Client initialClient
    ) {
        this.properties = properties;
        this.activeClient.set(initialClient);
        String envKey = System.getenv("AWS_ACCESS_KEY_ID");
        String initialMasked = maskKey(envKey != null && !envKey.isBlank()
            ? envKey
            : ("localstack".equalsIgnoreCase(properties.getMode()) ? "test" : "DEFAULT_CHAIN"));
        this.sessionInfo.set(new SessionInfo(
            true,
            properties.getMode(),
            properties.getRegion(),
            "aws".equalsIgnoreCase(properties.getMode()) ? null : properties.getEndpointUrl(),
            initialMasked,
            properties.getDataSourceLabel()
        ));
    }

    public S3Client getClient() {
        return activeClient.get();
    }

    public SessionInfo getSessionInfo() {
        return sessionInfo.get();
    }

    public synchronized SessionInfo switchToLocalStack(
        String endpointUrl,
        String accessKeyId,
        String secretAccessKey,
        String region
    ) {
        String resolvedEndpoint = (endpointUrl == null || endpointUrl.isBlank())
            ? "http://localhost:4566" : endpointUrl.trim();
        String resolvedRegion = (region == null || region.isBlank())
            ? "us-east-1" : region.trim();
        String resolvedKey = (accessKeyId == null || accessKeyId.isBlank())
            ? "test" : accessKeyId.trim();
        String resolvedSecret = (secretAccessKey == null || secretAccessKey.isBlank())
            ? "test" : secretAccessKey.trim();

        AwsCredentialsProvider creds = StaticCredentialsProvider.create(
            AwsBasicCredentials.create(resolvedKey, resolvedSecret)
        );

        S3Client newClient = buildClient(resolvedRegion, creds, resolvedEndpoint, true);
        replaceClient(newClient);

        SessionInfo info = new SessionInfo(
            true, "localstack", resolvedRegion, resolvedEndpoint, maskKey(resolvedKey), "LOCALSTACK"
        );
        sessionInfo.set(info);
        properties.setMode("localstack");
        properties.setRegion(resolvedRegion);
        properties.setEndpointUrl(resolvedEndpoint);
        log.info("Switched active S3 session to LOCALSTACK (endpoint={}, region={}, key={})",
            resolvedEndpoint, resolvedRegion, info.maskedAccessKeyId());
        return info;
    }

    public synchronized SessionInfo switchToAws(
        String accessKeyId,
        String secretAccessKey,
        String sessionToken,
        String region
    ) {
        String resolvedRegion = (region == null || region.isBlank()) ? "us-east-1" : region.trim();
        AwsCredentialsProvider creds;
        String masked;

        if (accessKeyId != null && !accessKeyId.isBlank() && secretAccessKey != null && !secretAccessKey.isBlank()) {
            if (sessionToken != null && !sessionToken.isBlank()) {
                creds = StaticCredentialsProvider.create(
                    AwsSessionCredentials.create(accessKeyId.trim(), secretAccessKey.trim(), sessionToken.trim())
                );
            } else {
                creds = StaticCredentialsProvider.create(
                    AwsBasicCredentials.create(accessKeyId.trim(), secretAccessKey.trim())
                );
            }
            masked = maskKey(accessKeyId.trim());
        } else {
            creds = DefaultCredentialsProvider.create();
            masked = "DEFAULT_CHAIN";
        }

        S3Client newClient = buildClient(resolvedRegion, creds, null, false);
        replaceClient(newClient);

        SessionInfo info = new SessionInfo(
            true, "aws", resolvedRegion, null, masked, "AWS_LIVE"
        );
        sessionInfo.set(info);
        properties.setMode("aws");
        properties.setRegion(resolvedRegion);
        log.info("Switched active S3 session to AWS_LIVE (region={}, key={})", resolvedRegion, masked);
        return info;
    }

    public synchronized void markLoggedOut() {
        SessionInfo current = sessionInfo.get();
        sessionInfo.set(new SessionInfo(
            false,
            current.mode(),
            current.region(),
            current.endpointUrl(),
            null,
            current.dataSourceLabel()
        ));
    }

    private S3Client buildClient(
        String region,
        AwsCredentialsProvider credentialsProvider,
        String endpointUrl,
        boolean forcePathStyle
    ) {
        Duration timeout = Duration.ofSeconds(Math.max(3, properties.getTimeoutSeconds()));
        ClientOverrideConfiguration overrideConfig = ClientOverrideConfiguration.builder()
            .apiCallTimeout(timeout.plusSeconds(5))
            .apiCallAttemptTimeout(timeout)
            .retryPolicy(RetryPolicy.builder().numRetries(Math.max(0, properties.getMaxRetries())).build())
            .build();

        S3ClientBuilder builder = S3Client.builder()
            .region(Region.of(region))
            .credentialsProvider(credentialsProvider)
            .httpClientBuilder(UrlConnectionHttpClient.builder()
                .connectionTimeout(Duration.ofSeconds(5))
                .socketTimeout(timeout))
            .overrideConfiguration(overrideConfig)
            .serviceConfiguration(S3Configuration.builder()
                .pathStyleAccessEnabled(forcePathStyle)
                .build());

        if (endpointUrl != null && !endpointUrl.isBlank()) {
            builder.endpointOverride(URI.create(endpointUrl));
        }

        return builder.build();
    }

    private void replaceClient(S3Client newClient) {
        S3Client old = activeClient.getAndSet(newClient);
        if (old != null) {
            try {
                old.close();
            } catch (Exception ignored) {}
        }
    }

    private String maskKey(String key) {
        if (key == null || key.isBlank()) return "none";
        if ("test".equalsIgnoreCase(key) || "DEFAULT_CHAIN".equals(key)) return key;
        if (key.length() <= 6) return "***" + key.substring(Math.max(0, key.length() - 2));
        return key.substring(0, 4) + "****" + key.substring(key.length() - 4);
    }

    @PreDestroy
    public void shutdown() {
        S3Client client = activeClient.getAndSet(null);
        if (client != null) {
            try {
                client.close();
            } catch (Exception ignored) {}
        }
    }
}
