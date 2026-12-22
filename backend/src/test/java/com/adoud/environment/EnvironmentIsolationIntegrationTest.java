package com.adoud.environment;

import com.adoud.environment.service.EnvironmentService;
import com.adoud.repository.*;
import com.adoud.s3.scanner.BucketInspectionResult;
import com.adoud.s3.scanner.BucketInspectionResult.*;
import com.adoud.s3.scanner.ConfigResult;
import com.adoud.s3.scanner.S3BucketProvider;
import com.adoud.s3.scanner.S3BucketProvider.BucketBasicInfo;
import com.adoud.s3.service.S3AuditService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.TestPropertySource;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@SpringBootTest
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:adoudenvtest;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "adoud.s3.mode=localstack",
    "adoud.modules.iam-url=http://127.0.0.1:19991/api/iam",
    "adoud.modules.ec2-url=http://127.0.0.1:19992/api/ec2",
    "adoud.modules.cloudtrail-url=http://127.0.0.1:19993/api/cloudtrail",
    "adoud.modules.cloudwatch-url=http://127.0.0.1:19994/api/v1/cloudwatch"
})
class EnvironmentIsolationIntegrationTest {

    @MockBean
    private S3BucketProvider bucketProvider;

    @Autowired
    private EnvironmentService environmentService;

    @Autowired
    private S3AuditService s3AuditService;

    @Autowired
    private S3BucketRepository bucketRepository;

    @Autowired
    private S3SecurityFindingRepository findingRepository;

    @Autowired
    private CloudResourceRepository cloudResourceRepository;

    @BeforeEach
    void setup() {
        cloudResourceRepository.deleteAll();
        findingRepository.deleteAll();
        bucketRepository.deleteAll();
        environmentService.setActiveEnvironment(EnvironmentService.ENV_LOCALSTACK);
        when(bucketProvider.getDataSourceLabel()).thenReturn("LOCALSTACK");
        when(bucketProvider.isDemoMode()).thenReturn(false);
    }

    @Test
    void localstackAndAwsResourcesRemainStrictlyIsolated() {
        Instant now = Instant.now();
        when(bucketProvider.listBuckets()).thenReturn(List.of(new BucketBasicInfo("ls-only-bucket", now)));
        when(bucketProvider.inspectBucket(eq("ls-only-bucket"), any())).thenReturn(new BucketInspectionResult(
            "ls-only-bucket", now, "LOCALSTACK",
            ConfigResult.available("us-east-1"),
            ConfigResult.notConfigured("missing"),
            ConfigResult.notConfigured("none"),
            ConfigResult.disabledByOwnership("disabled"),
            ConfigResult.available("BucketOwnerEnforced"),
            ConfigResult.notConfigured("missing"),
            ConfigResult.notConfigured("missing"),
            ConfigResult.notConfigured("missing")
        ));

        // 1. Scan in LOCALSTACK
        s3AuditService.scanAllBuckets();
        assertThat(s3AuditService.getOverview().totalBuckets()).isEqualTo(1);
        assertThat(s3AuditService.getOverview().openFindings()).isGreaterThan(0);

        // 2. Switch to AWS -> must show 0 buckets and 0 findings (zero leakage!)
        environmentService.setActiveEnvironment(EnvironmentService.ENV_AWS);
        assertThat(s3AuditService.getOverview().totalBuckets()).isZero();
        assertThat(s3AuditService.getOverview().openFindings()).isZero();

        // 3. Scan a different bucket in AWS
        when(bucketProvider.getDataSourceLabel()).thenReturn("AWS_LIVE");
        when(bucketProvider.listBuckets()).thenReturn(List.of(new BucketBasicInfo("aws-prod-bucket", now)));
        when(bucketProvider.inspectBucket(eq("aws-prod-bucket"), any())).thenReturn(new BucketInspectionResult(
            "aws-prod-bucket", now, "AWS_LIVE",
            ConfigResult.available("ap-south-1"),
            ConfigResult.available(new PublicAccessBlockData(true, true, true, true)),
            ConfigResult.notConfigured("none"),
            ConfigResult.disabledByOwnership("disabled"),
            ConfigResult.available("BucketOwnerEnforced"),
            ConfigResult.available(new EncryptionData("AES256", null, true)),
            ConfigResult.available("Enabled"),
            ConfigResult.available(new LoggingData(true, "log-bucket", "p/"))
        ));
        s3AuditService.scanAllBuckets();
        assertThat(s3AuditService.getOverview().totalBuckets()).isEqualTo(1);
        assertThat(s3AuditService.getOverview().secureBuckets()).isEqualTo(1);

        // 4. Switch back to LOCALSTACK -> original LocalStack data is preserved untouched
        environmentService.setActiveEnvironment(EnvironmentService.ENV_LOCALSTACK);
        assertThat(s3AuditService.getOverview().totalBuckets()).isEqualTo(1);
        assertThat(s3AuditService.listBuckets(null, null, null, null, null, "bucketName", "asc", 0, 10).items().get(0).bucketName())
            .isEqualTo("ls-only-bucket");
    }
}
