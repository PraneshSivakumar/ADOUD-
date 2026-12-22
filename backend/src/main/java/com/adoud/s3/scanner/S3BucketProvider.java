package com.adoud.s3.scanner;

import java.time.Instant;
import java.util.List;

public interface S3BucketProvider {

    record BucketBasicInfo(String name, Instant creationDate) {}

    List<BucketBasicInfo> listBuckets();

    BucketInspectionResult inspectBucket(String bucketName, Instant creationDate);

    String getDataSourceLabel();

    boolean isDemoMode();
}
