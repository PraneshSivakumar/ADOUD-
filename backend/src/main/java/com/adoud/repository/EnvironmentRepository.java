package com.adoud.repository;

import com.adoud.entity.CloudEnvironment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EnvironmentRepository extends JpaRepository<CloudEnvironment, Long> {
    Optional<CloudEnvironment> findByEnvironmentId(String environmentId);
    Optional<CloudEnvironment> findByEnvironmentType(String environmentType);
    Optional<CloudEnvironment> findFirstByActiveTrue();
}
