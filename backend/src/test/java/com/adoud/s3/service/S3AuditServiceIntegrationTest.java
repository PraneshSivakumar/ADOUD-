package com.adoud.s3.service;

import com.adoud.dashboard.dto.DashboardOverviewDto;
import com.adoud.dashboard.service.DashboardService;
import com.adoud.exception.S3AuditException;
import com.adoud.repository.*;
import com.adoud.s3.dto.S3FindingDto;
import com.adoud.s3.dto.S3ScanHistoryDto;
import com.adoud.s3.dto.VerifyFixResponseDto;
import com.adoud.s3.scanner.BucketInspectionResult;
import com.adoud.s3.scanner.BucketInspectionResult.*;
import com.adoud.s3.scanner.ConfigResult;
import com.adoud.s3.scanner.S3BucketProvider;
import com.adoud.s3.scanner.S3BucketProvider.BucketBasicInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.TestPropertySource;
import software.amazon.awssdk.core.exception.SdkClientException;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@SpringBootTest
@TestPropertySource(properties = {
    "spring.datasource.url=jdbc:h2:mem:adoudtest;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "adoud.s3.mode=localstack",
    "adoud.modules.iam-url=http://127.0.0.1:19991/api/iam",
    "adoud.modules.ec2-url=http://127.0.0.1:19992/api/ec2",
    "adoud.modules.cloudtrail-url=http://127.0.0.1:19993/api/cloudtrail",
    "adoud.modules.cloudwatch-url=http://127.0.0.1:19994/api/v1/cloudwatch"
})
class S3AuditServiceIntegrationTest {

    @MockBean
    private S3BucketProvider bucketProvider;

    @Autowired
    private S3AuditService s3AuditService;

    @Autowired
    private DashboardService dashboardService;

    @Autowired
    private S3BucketRepository bucketRepository;

    @Autowired
    private S3SecurityFindingRepository findingRepository;

    @Autowired
    private SecurityFindingRepository unifiedFindingRepository;

    @Autowired
    private S3ScanHistoryRepository scanHistoryRepository;

    @BeforeEach
    void cleanDb() {
        findingRepository.deleteAll();
        unifiedFindingRepository.deleteAll();
        scanHistoryRepository.deleteAll();
        bucketRepository.deleteAll();
        when(bucketProvider.getDataSourceLabel()).thenReturn("LOCALSTACK");
        when(bucketProvider.isDemoMode()).thenReturn(false);
    }

    @Test
    void emptyBucketListCompletesGracefully() {
        when(bucketProvider.listBuckets()).thenReturn(List.of());

        S3ScanHistoryDto scan = s3AuditService.scanAllBuckets();
        assertThat(scan.status()).isEqualTo("COMPLETED");
        assertThat(scan.bucketsScanned()).isZero();
        assertThat(scan.findingsDetected()).isZero();

        DashboardOverviewDto overview = dashboardService.getOverview();
        assertThat(overview.totalS3Buckets()).isZero();
        assertThat(overview.totalEc2Instances()).isNull(); // Never fabricated!
        assertThat(overview.totalIamIdentities()).isNull();
    }

    @Test
    void s3ConnectionFailureRecordsFailedScanAndThrows() {
        when(bucketProvider.listBuckets()).thenThrow(SdkClientException.create("Connection refused"));

        assertThatThrownBy(() -> s3AuditService.scanAllBuckets())
            .isInstanceOf(S3AuditException.class)
            .hasMessageContaining("Connection refused");

        var scans = scanHistoryRepository.findAll();
        assertThat(scans).hasSize(1);
        assertThat(scans.get(0).getStatus()).isEqualTo("FAILED");
    }

    @Test
    void verifyFixWorkflowStaysOpenWhenUnfixedAndResolvesWhenFixed() {
        Instant created = Instant.now();
        when(bucketProvider.listBuckets()).thenReturn(List.of(new BucketBasicInfo("verify-demo-bucket", created)));

        // Initial risky inspection (no encryption, no versioning, no logging, PAB off)
        BucketInspectionResult unencrypted = new BucketInspectionResult(
            "verify-demo-bucket", created, "LOCALSTACK",
            ConfigResult.available("us-east-1"),
            ConfigResult.available(new PublicAccessBlockData(true, true, true, true)),
            ConfigResult.notConfigured("none"),
            ConfigResult.disabledByOwnership("disabled"),
            ConfigResult.available("BucketOwnerEnforced"),
            ConfigResult.notConfigured("No default encryption"),
            ConfigResult.available("Enabled"),
            ConfigResult.available(new LoggingData(true, "log-bucket", "p/"))
        );
        when(bucketProvider.inspectBucket(eq("verify-demo-bucket"), any())).thenReturn(unencrypted);

        S3ScanHistoryDto scan = s3AuditService.scanAllBuckets();
        assertThat(scan.bucketsScanned()).isEqualTo(1);
        assertThat(scan.findingsDetected()).isEqualTo(1);

        List<S3FindingDto> findings = s3AuditService.listFindings("verify-demo-bucket", null, "OPEN", null, null, 0, 10).items();
        assertThat(findings).hasSize(1);
        Long findingId = findings.get(0).id();

        // Verify Fix BEFORE actual fix -> stays OPEN
        VerifyFixResponseDto stillOpen = s3AuditService.verifyFix(findingId);
        assertThat(stillOpen.verifiedResolved()).isFalse();
        assertThat(stillOpen.currentStatus()).isEqualTo("OPEN");
        assertThat(stillOpen.reason()).contains("still present");

        // Now simulate bucket encryption fixed in S3
        BucketInspectionResult encrypted = new BucketInspectionResult(
            "verify-demo-bucket", created, "LOCALSTACK",
            ConfigResult.available("us-east-1"),
            ConfigResult.available(new PublicAccessBlockData(true, true, true, true)),
            ConfigResult.notConfigured("none"),
            ConfigResult.disabledByOwnership("disabled"),
            ConfigResult.available("BucketOwnerEnforced"),
            ConfigResult.available(new EncryptionData("AES256", null, true)),
            ConfigResult.available("Enabled"),
            ConfigResult.available(new LoggingData(true, "log-bucket", "p/"))
        );
        when(bucketProvider.inspectBucket(eq("verify-demo-bucket"), any())).thenReturn(encrypted);

        // Verify Fix AFTER fix -> RESOLVED
        VerifyFixResponseDto resolved = s3AuditService.verifyFix(findingId);
        assertThat(resolved.verifiedResolved()).isTrue();
        assertThat(resolved.currentStatus()).isEqualTo("RESOLVED");
        assertThat(resolved.verifiedAt()).isNotNull();

        // Confirm unified dashboard reflects resolved finding
        DashboardOverviewDto overview = dashboardService.getOverview();
        assertThat(overview.resolvedFindings()).isEqualTo(1);
        assertThat(overview.openSecurityFindings()).isZero();
    }
}
