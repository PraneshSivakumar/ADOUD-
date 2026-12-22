package com.adoud.repository;

import com.adoud.entity.CloudResource;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CloudResourceRepository extends JpaRepository<CloudResource, Long> {
    List<CloudResource> findByEnvironmentId(String environmentId);
    List<CloudResource> findByEnvironmentIdAndModuleName(String environmentId, String moduleName);
    Optional<CloudResource> findByEnvironmentIdAndModuleNameAndResourceId(String environmentId, String moduleName, String resourceId);
    long countByEnvironmentId(String environmentId);
    long countByEnvironmentIdAndModuleName(String environmentId, String moduleName);
}
