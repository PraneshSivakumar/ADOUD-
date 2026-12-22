package com.adoud.s3.rules;

import com.adoud.s3.scanner.BucketInspectionResult;
import com.adoud.s3.scanner.BucketInspectionResult.*;
import com.adoud.s3.scanner.ConfigResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class S3SecurityRulesTest {

    private BlockPublicAccessRule pabRule;
    private BucketPolicyRule policyRule;
    private AclPermissionRule aclRule;
    private EncryptionRule encryptionRule;
    private VersioningRule versioningRule;
    private LoggingRule loggingRule;

    @BeforeEach
    void setUp() {
        pabRule = new BlockPublicAccessRule();
        policyRule = new BucketPolicyRule(new PolicyAnalyzer(new ObjectMapper()));
        aclRule = new AclPermissionRule();
        encryptionRule = new EncryptionRule();
        versioningRule = new VersioningRule();
        loggingRule = new LoggingRule();
    }

    private BucketInspectionResult buildInspection(
        ConfigResult<PublicAccessBlockData> pab,
        ConfigResult<String> policy,
        ConfigResult<AclData> acl,
        ConfigResult<String> ownership,
        ConfigResult<EncryptionData> encryption,
        ConfigResult<String> versioning,
        ConfigResult<LoggingData> logging
    ) {
        return new BucketInspectionResult(
            "test-bucket", Instant.now(), "LOCALSTACK",
            ConfigResult.available("us-east-1"),
            pab, policy, acl, ownership, encryption, versioning, logging
        );
    }

    @Test
    void secureBucketPassesAllSixRules() {
        BucketInspectionResult secure = buildInspection(
            ConfigResult.available(new PublicAccessBlockData(true, true, true, true)),
            ConfigResult.available("{\"Version\":\"2012-10-17\",\"Statement\":[{\"Sid\":\"DenyHttp\",\"Effect\":\"Deny\",\"Principal\":\"*\",\"Action\":\"s3:*\",\"Resource\":\"arn:aws:s3:::test-bucket/*\",\"Condition\":{\"Bool\":{\"aws:SecureTransport\":\"false\"}}}]}"),
            ConfigResult.disabledByOwnership("ACLs disabled"),
            ConfigResult.available("BucketOwnerEnforced"),
            ConfigResult.available(new EncryptionData("AES256", null, true)),
            ConfigResult.available("Enabled"),
            ConfigResult.available(new LoggingData(true, "log-bucket", "test-bucket/"))
        );

        assertThat(pabRule.evaluate(secure).triggered()).isFalse();
        assertThat(policyRule.evaluate(secure).triggered()).isFalse();
        assertThat(aclRule.evaluate(secure).triggered()).isFalse();
        assertThat(encryptionRule.evaluate(secure).triggered()).isFalse();
        assertThat(versioningRule.evaluate(secure).triggered()).isFalse();
        assertThat(loggingRule.evaluate(secure).triggered()).isFalse();
    }

    @Test
    void missingAndPartialPublicAccessBlockProduceCorrectSeverities() {
        var missing = buildInspection(
            ConfigResult.notConfigured("missing"),
            ConfigResult.notConfigured("none"),
            ConfigResult.disabledByOwnership("disabled"),
            ConfigResult.available("BucketOwnerEnforced"),
            ConfigResult.available(new EncryptionData("AES256", null, true)),
            ConfigResult.available("Enabled"),
            ConfigResult.available(new LoggingData(true, "log-bucket", "prefix/"))
        );
        var resMissing = pabRule.evaluate(missing);
        assertThat(resMissing.triggered()).isTrue();
        assertThat(resMissing.severity()).isEqualTo(Severity.HIGH);

        var partial = buildInspection(
            ConfigResult.available(new PublicAccessBlockData(true, true, false, true)),
            ConfigResult.notConfigured("none"),
            ConfigResult.disabledByOwnership("disabled"),
            ConfigResult.available("BucketOwnerEnforced"),
            ConfigResult.available(new EncryptionData("AES256", null, true)),
            ConfigResult.available("Enabled"),
            ConfigResult.available(new LoggingData(true, "log-bucket", "prefix/"))
        );
        var resPartial = pabRule.evaluate(partial);
        assertThat(resPartial.triggered()).isTrue();
        assertThat(resPartial.severity()).isEqualTo(Severity.MEDIUM);
    }

    @Test
    void policyAnalyzerEvaluatesContextProperly() {
        // 1. Public Write -> CRITICAL
        var publicWrite = buildInspection(
            ConfigResult.available(new PublicAccessBlockData(false, false, false, false)),
            ConfigResult.available("{\"Version\":\"2012-10-17\",\"Statement\":[{\"Sid\":\"PubWrite\",\"Effect\":\"Allow\",\"Principal\":\"*\",\"Action\":\"s3:PutObject\",\"Resource\":\"arn:aws:s3:::test-bucket/*\"}]}"),
            ConfigResult.disabledByOwnership("disabled"), ConfigResult.available("BucketOwnerEnforced"),
            ConfigResult.available(new EncryptionData("AES256", null, true)),
            ConfigResult.available("Enabled"), ConfigResult.available(new LoggingData(true, "log", "p/"))
        );
        assertThat(policyRule.evaluate(publicWrite).severity()).isEqualTo(Severity.CRITICAL);

        // 2. Public Read -> HIGH
        var publicRead = buildInspection(
            ConfigResult.available(new PublicAccessBlockData(false, false, false, false)),
            ConfigResult.available("{\"Version\":\"2012-10-17\",\"Statement\":[{\"Sid\":\"PubRead\",\"Effect\":\"Allow\",\"Principal\":{\"AWS\":\"*\"},\"Action\":\"s3:GetObject\",\"Resource\":\"arn:aws:s3:::test-bucket/*\"}]}"),
            ConfigResult.disabledByOwnership("disabled"), ConfigResult.available("BucketOwnerEnforced"),
            ConfigResult.available(new EncryptionData("AES256", null, true)),
            ConfigResult.available("Enabled"), ConfigResult.available(new LoggingData(true, "log", "p/"))
        );
        assertThat(policyRule.evaluate(publicRead).severity()).isEqualTo(Severity.HIGH);

        // 3. Conditional wildcard -> MEDIUM
        var conditional = buildInspection(
            ConfigResult.available(new PublicAccessBlockData(true, true, true, true)),
            ConfigResult.available("{\"Version\":\"2012-10-17\",\"Statement\":[{\"Sid\":\"VpcRead\",\"Effect\":\"Allow\",\"Principal\":\"*\",\"Action\":\"s3:GetObject\",\"Resource\":\"arn:aws:s3:::test-bucket/*\",\"Condition\":{\"StringEquals\":{\"aws:SourceVpce\":\"vpce-123\"}}}]}"),
            ConfigResult.disabledByOwnership("disabled"), ConfigResult.available("BucketOwnerEnforced"),
            ConfigResult.available(new EncryptionData("AES256", null, true)),
            ConfigResult.available("Enabled"), ConfigResult.available(new LoggingData(true, "log", "p/"))
        );
        assertThat(policyRule.evaluate(conditional).severity()).isEqualTo(Severity.MEDIUM);

        // 4. Scoped IAM principal least privilege -> PASS (must NOT blindly flag resource wildcard)
        var scoped = buildInspection(
            ConfigResult.available(new PublicAccessBlockData(true, true, true, true)),
            ConfigResult.available("{\"Version\":\"2012-10-17\",\"Statement\":[{\"Sid\":\"AppRead\",\"Effect\":\"Allow\",\"Principal\":{\"AWS\":\"arn:aws:iam::123456789012:role/app\"},\"Action\":\"s3:GetObject\",\"Resource\":\"arn:aws:s3:::test-bucket/*\"}]}"),
            ConfigResult.disabledByOwnership("disabled"), ConfigResult.available("BucketOwnerEnforced"),
            ConfigResult.available(new EncryptionData("AES256", null, true)),
            ConfigResult.available("Enabled"), ConfigResult.available(new LoggingData(true, "log", "p/"))
        );
        assertThat(policyRule.evaluate(scoped).triggered()).isFalse();
    }

    @Test
    void aclRuleFlagsPublicGrantsAndIgnoresLogDelivery() {
        var publicAcl = buildInspection(
            ConfigResult.notConfigured("none"), ConfigResult.notConfigured("none"),
            ConfigResult.available(new AclData("owner1", "me", List.of(
                new AclGrantData("Group", "http://acs.amazonaws.com/groups/global/AllUsers", null, null, "READ"),
                new AclGrantData("Group", "http://acs.amazonaws.com/groups/s3/LogDelivery", null, null, "WRITE")
            ))),
            ConfigResult.available("ObjectWriter"),
            ConfigResult.available(new EncryptionData("AES256", null, true)),
            ConfigResult.available("Enabled"), ConfigResult.available(new LoggingData(true, "log", "p/"))
        );
        var res = aclRule.evaluate(publicAcl);
        assertThat(res.triggered()).isTrue();
        assertThat(res.severity()).isEqualTo(Severity.HIGH);
        assertThat(res.evidence()).doesNotContain("LogDelivery");

        var logOnly = buildInspection(
            ConfigResult.notConfigured("none"), ConfigResult.notConfigured("none"),
            ConfigResult.available(new AclData("owner1", "me", List.of(
                new AclGrantData("Group", "http://acs.amazonaws.com/groups/s3/LogDelivery", null, null, "WRITE")
            ))),
            ConfigResult.available("BucketOwnerPreferred"),
            ConfigResult.available(new EncryptionData("AES256", null, true)),
            ConfigResult.available("Enabled"), ConfigResult.available(new LoggingData(true, "log", "p/"))
        );
        assertThat(aclRule.evaluate(logOnly).triggered()).isFalse();
    }

    @Test
    void encryptionRuleDoesNotFalsePositiveOnApiErrorOrAccessDenied() {
        var accessDenied = buildInspection(
            ConfigResult.available(new PublicAccessBlockData(true, true, true, true)),
            ConfigResult.notConfigured("none"), ConfigResult.disabledByOwnership("d"),
            ConfigResult.available("BucketOwnerEnforced"),
            ConfigResult.accessDenied("AccessDenied calling GetBucketEncryption"),
            ConfigResult.available("Enabled"), ConfigResult.available(new LoggingData(true, "log", "p/"))
        );
        var resDenied = encryptionRule.evaluate(accessDenied);
        assertThat(resDenied.triggered()).isFalse();
        assertThat(resDenied.inconclusive()).isTrue();

        var missing = buildInspection(
            ConfigResult.available(new PublicAccessBlockData(true, true, true, true)),
            ConfigResult.notConfigured("none"), ConfigResult.disabledByOwnership("d"),
            ConfigResult.available("BucketOwnerEnforced"),
            ConfigResult.notConfigured("ServerSideEncryptionConfigurationNotFoundError"),
            ConfigResult.available("Enabled"), ConfigResult.available(new LoggingData(true, "log", "p/"))
        );
        var resMissing = encryptionRule.evaluate(missing);
        assertThat(resMissing.triggered()).isTrue();
        assertThat(resMissing.severity()).isEqualTo(Severity.MEDIUM);
    }

    @Test
    void versioningAndLoggingRulesDetectMisconfigurationsAndHandleUnsupportedApis() {
        var disabled = buildInspection(
            ConfigResult.available(new PublicAccessBlockData(true, true, true, true)),
            ConfigResult.notConfigured("none"), ConfigResult.disabledByOwnership("d"),
            ConfigResult.available("BucketOwnerEnforced"),
            ConfigResult.available(new EncryptionData("AES256", null, true)),
            ConfigResult.available("Suspended"),
            ConfigResult.notConfigured("no logging")
        );
        assertThat(versioningRule.evaluate(disabled).triggered()).isTrue();
        assertThat(versioningRule.evaluate(disabled).severity()).isEqualTo(Severity.LOW);
        assertThat(loggingRule.evaluate(disabled).triggered()).isTrue();
        assertThat(loggingRule.evaluate(disabled).severity()).isEqualTo(Severity.LOW);

        var unsupported = buildInspection(
            ConfigResult.available(new PublicAccessBlockData(true, true, true, true)),
            ConfigResult.notConfigured("none"), ConfigResult.disabledByOwnership("d"),
            ConfigResult.available("BucketOwnerEnforced"),
            ConfigResult.available(new EncryptionData("AES256", null, true)),
            ConfigResult.available("Enabled"),
            ConfigResult.unsupported("LocalStack unsupported")
        );
        assertThat(loggingRule.evaluate(unsupported).triggered()).isFalse();
        assertThat(loggingRule.evaluate(unsupported).inconclusive()).isTrue();
    }
}
