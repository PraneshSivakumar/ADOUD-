package com.adoud.s3.scanner;

import java.time.Instant;
import java.util.List;

public record BucketInspectionResult(
    String bucketName,
    Instant creationDate,
    String dataSource,
    ConfigResult<String> region,
    ConfigResult<PublicAccessBlockData> publicAccessBlock,
    ConfigResult<String> bucketPolicy,
    ConfigResult<AclData> acl,
    ConfigResult<String> ownershipControls,
    ConfigResult<EncryptionData> encryption,
    ConfigResult<String> versioning,
    ConfigResult<LoggingData> logging
) {
    public record PublicAccessBlockData(
        boolean blockPublicAcls,
        boolean ignorePublicAcls,
        boolean blockPublicPolicy,
        boolean restrictPublicBuckets
    ) {
        public boolean allBlocked() {
            return blockPublicAcls && ignorePublicAcls && blockPublicPolicy && restrictPublicBuckets;
        }
        public boolean noneBlocked() {
            return !blockPublicAcls && !ignorePublicAcls && !blockPublicPolicy && !restrictPublicBuckets;
        }
    }

    public record AclGrantData(
        String granteeType,
        String granteeUri,
        String granteeId,
        String displayName,
        String permission
    ) {}

    public record AclData(
        String ownerId,
        String ownerDisplayName,
        List<AclGrantData> grants
    ) {}

    public record EncryptionData(
        String sseAlgorithm,
        String kmsMasterKeyId,
        Boolean bucketKeyEnabled
    ) {}

    public record LoggingData(
        boolean enabled,
        String targetBucket,
        String targetPrefix
    ) {}
}
