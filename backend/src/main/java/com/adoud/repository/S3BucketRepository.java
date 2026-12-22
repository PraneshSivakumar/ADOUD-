package com.adoud.repository;

import com.adoud.entity.S3Bucket;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface S3BucketRepository extends JpaRepository<S3Bucket, Long>, JpaSpecificationExecutor<S3Bucket> {
    Optional<S3Bucket> findByEnvironmentIdAndBucketName(String environmentId, String bucketName);
    List<S3Bucket> findByEnvironmentId(String environmentId);
    long countByEnvironmentId(String environmentId);
    long countByEnvironmentIdAndSecurityStatus(String environmentId, String securityStatus);
    long countByEnvironmentIdAndPublicAccessStatus(String environmentId, String publicAccessStatus);
    long countByEnvironmentIdAndEncryptionStatusIn(String environmentId, Collection<String> statuses);
    long countByEnvironmentIdAndVersioningStatusIn(String environmentId, Collection<String> statuses);
    long countByEnvironmentIdAndLoggingStatusIn(String environmentId, Collection<String> statuses);

    Optional<S3Bucket> findByBucketName(String bucketName);
    long countBySecurityStatus(String securityStatus);
    long countByPublicAccessStatus(String publicAccessStatus);
    long countByEncryptionStatusNot(String encryptionStatus);
    long countByEncryptionStatusIn(Collection<String> statuses);
    long countByVersioningStatusIn(Collection<String> statuses);
    long countByLoggingStatusIn(Collection<String> statuses);
}
