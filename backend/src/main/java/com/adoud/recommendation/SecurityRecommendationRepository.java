package com.adoud.recommendation;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SecurityRecommendationRepository extends JpaRepository<SecurityRecommendation, Long> {

    Optional<SecurityRecommendation> findFirstByModuleNameIgnoreCaseAndResourceIdAndIssueTypeIgnoreCaseAndStatusNot(
        String moduleName, String resourceId, String issueType, String status
    );

    List<SecurityRecommendation> findAllByOrderByUpdatedAtDesc();
}
