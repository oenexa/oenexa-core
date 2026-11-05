package org.oenexa.compliance.repository;

import org.oenexa.compliance.entity.DeviceIntelligenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DeviceIntelligenceRepository extends JpaRepository<DeviceIntelligenceEntity, Long> {
    List<DeviceIntelligenceEntity> findByCustomerId(String customerId);
    List<DeviceIntelligenceEntity> findByDeviceId(String deviceId);
    List<DeviceIntelligenceEntity> findByDeviceFingerprint(String deviceFingerprint);
    Optional<DeviceIntelligenceEntity> findTopByCustomerIdOrderByCreatedAtDesc(String customerId);
    Optional<DeviceIntelligenceEntity> findTopByCustomerIdAndIdNotOrderByCreatedAtDesc(String customerId, Long id);
}
