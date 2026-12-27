package com.adoud.repository;

import com.adoud.entity.S3SecurityFinding;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import java.util.List;
import java.util.Optional;

public interface S3SecurityFindingRepository extends JpaRepository<S3SecurityFinding, Long>, JpaSpecificationExecutor<S3SecurityFinding> {
    Optional<S3SecurityFinding> findByFindingCode(String findingCode);
    Optional<S3SecurityFinding> findByEnvironmentIdAndBucketNameAndRuleId(String environmentId, String bucketName, String ruleId);
    List<S3SecurityFinding> findByEnvironmentId(String environmentId);
    List<S3SecurityFinding> findByEnvironmentIdAndBucketNameOrderByDetectedAtDesc(String environmentId, String bucketName);
    List<S3SecurityFinding> findByEnvironmentIdAndBucketNameAndStatus(String environmentId, String bucketName, String status);
    long countByEnvironmentId(String environmentId);
    long countByEnvironmentIdAndStatus(String environmentId, String status);
    long countByEnvironmentIdAndBucketNameAndStatus(String environmentId, String bucketName, String status);

    Optional<S3SecurityFinding> findByBucketNameAndRuleId(String bucketName, String ruleId);
    List<S3SecurityFinding> findByBucketNameOrderByDetectedAtDesc(String bucketName);
    List<S3SecurityFinding> findByBucketNameAndStatus(String bucketName, String status);
    long countByStatus(String status);
    long countBySeverityIgnoreCaseAndStatus(String severity, String status);
    long countBySeverityIgnoreCase(String severity);
    long countByBucketNameAndStatus(String bucketName, String status);
    List<S3SecurityFinding> findTop10ByOrderByDetectedAtDesc();
}
