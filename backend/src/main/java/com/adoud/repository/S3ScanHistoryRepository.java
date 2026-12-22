package com.adoud.repository;

import com.adoud.entity.S3ScanHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface S3ScanHistoryRepository extends JpaRepository<S3ScanHistory, Long> {
    Optional<S3ScanHistory> findByScanCode(String scanCode);
    Optional<S3ScanHistory> findFirstByEnvironmentIdOrderByStartedAtDesc(String environmentId);
    List<S3ScanHistory> findByEnvironmentIdOrderByStartedAtDesc(String environmentId);
    List<S3ScanHistory> findTop20ByEnvironmentIdAndTargetBucketOrderByStartedAtDesc(String environmentId, String targetBucket);
    Page<S3ScanHistory> findByEnvironmentIdOrderByStartedAtDesc(String environmentId, Pageable pageable);
    Page<S3ScanHistory> findByEnvironmentIdAndTargetBucketOrderByStartedAtDesc(String environmentId, String targetBucket, Pageable pageable);

    Optional<S3ScanHistory> findFirstByOrderByStartedAtDesc();
    List<S3ScanHistory> findTop20ByTargetBucketOrderByStartedAtDesc(String targetBucket);
    Page<S3ScanHistory> findAllByOrderByStartedAtDesc(Pageable pageable);
    Page<S3ScanHistory> findByTargetBucketOrderByStartedAtDesc(String targetBucket, Pageable pageable);
}
