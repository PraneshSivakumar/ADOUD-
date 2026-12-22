package com.adoud.repository;

import com.adoud.entity.CloudConnection;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface CloudConnectionRepository extends JpaRepository<CloudConnection, Long> {
    Optional<CloudConnection> findByName(String name);
}
