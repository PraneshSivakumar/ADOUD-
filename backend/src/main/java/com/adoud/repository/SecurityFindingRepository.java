package com.adoud.repository;

import com.adoud.entity.SecurityFinding;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SecurityFindingRepository extends JpaRepository<SecurityFinding, Long> {
    Optional<SecurityFinding> findByFindingCode(String findingCode);
    Optional<SecurityFinding> findBySourceFindingRef(String sourceFindingRef);
    long countByStatus(String status);
    long countBySeverityIgnoreCase(String severity);
    long countBySeverityIgnoreCaseAndStatus(String severity, String status);
    long countByService(String service);
    long countByServiceAndStatus(String service, String status);
    List<SecurityFinding> findTop15ByOrderByDetectedAtDesc();
}
