package com.adoud.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.client.config.ClientOverrideConfiguration;
import software.amazon.awssdk.core.retry.RetryPolicy;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.S3Configuration;

import java.net.URI;
import java.time.Duration;

/**
 * Configures the AWS SDK v2 S3Client for either LocalStack or real AWS.
 * Credentials are NEVER hardcoded for real AWS; DefaultCredentialsProvider reads
 * environment variables, IAM roles, or AWS shared config profiles.
 */
@Configuration
public class AwsS3Config {

    private static final Logger log = LoggerFactory.getLogger(AwsS3Config.class);

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "adoud.s3.mode", havingValue = "localstack", matchIfMissing = true)
    public S3Client localStackS3Client(AdoudS3Properties props) {
        String endpoint = props.getEndpointUrl();
        log.info("Initializing AWS SDK v2 S3Client in LOCALSTACK mode (region={}, endpoint={})",
            props.getRegion(), endpoint);

        String envKey = System.getenv("AWS_ACCESS_KEY_ID");
        String envSecret = System.getenv("AWS_SECRET_ACCESS_KEY");
        AwsCredentialsProvider credentialsProvider;
        if (envKey != null && !envKey.isBlank() && envSecret != null && !envSecret.isBlank()) {
            credentialsProvider = DefaultCredentialsProvider.create();
        } else {
            // Only used when explicitly targeting a local LocalStack endpoint
            credentialsProvider = StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test"));
        }

        return buildClient(props, credentialsProvider, endpoint, true);
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "adoud.s3.mode", havingValue = "aws")
    public S3Client awsLiveS3Client(AdoudS3Properties props) {
        log.info("Initializing AWS SDK v2 S3Client in AWS_LIVE mode (region={})", props.getRegion());
        String customEndpoint = (props.getEndpointUrl() != null && !props.getEndpointUrl().isBlank()
            && !props.getEndpointUrl().contains("localhost") && !props.getEndpointUrl().contains("127.0.0.1"))
            ? props.getEndpointUrl() : null;
        return buildClient(props, DefaultCredentialsProvider.create(), customEndpoint, false);
    }

    private S3Client buildClient(AdoudS3Properties props,
                                 AwsCredentialsProvider credentialsProvider,
                                 String endpointUrl,
                                 boolean forcePathStyle) {
        Duration timeout = Duration.ofSeconds(Math.max(3, props.getTimeoutSeconds()));
        ClientOverrideConfiguration overrideConfig = ClientOverrideConfiguration.builder()
            .apiCallTimeout(timeout.plusSeconds(5))
            .apiCallAttemptTimeout(timeout)
            .retryPolicy(RetryPolicy.builder().numRetries(Math.max(0, props.getMaxRetries())).build())
            .build();

        S3ClientBuilder builder = S3Client.builder()
            .region(Region.of(props.getRegion()))
            .credentialsProvider(credentialsProvider)
            .httpClientBuilder(UrlConnectionHttpClient.builder()
                .connectionTimeout(Duration.ofSeconds(5))
                .socketTimeout(timeout))
            .overrideConfiguration(overrideConfig)
            .serviceConfiguration(S3Configuration.builder()
                .pathStyleAccessEnabled(forcePathStyle || props.isPathStyleAccess())
                .build());

        if (endpointUrl != null && !endpointUrl.isBlank()) {
            builder.endpointOverride(URI.create(endpointUrl));
        }

        return builder.build();
    }
}
