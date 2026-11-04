package org.oenexa.compliance.repository;

import org.oenexa.compliance.entity.DeviceIntelligenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DeviceIntelligenceRepository extends JpaRepository<DeviceIntelligenceEntity, Long> {
    List<DeviceIntelligenceEntity> findByCustomerId(String customerId);
}
