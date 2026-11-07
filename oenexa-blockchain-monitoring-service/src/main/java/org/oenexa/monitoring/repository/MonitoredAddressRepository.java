package org.oenexa.monitoring.repository;

import org.oenexa.monitoring.entity.MonitoredAddressEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MonitoredAddressRepository extends JpaRepository<MonitoredAddressEntity, Long> {
    Optional<MonitoredAddressEntity> findByBlockchainIgnoreCaseAndAddressIgnoreCase(String blockchain, String address);
    List<MonitoredAddressEntity> findByUserId(Long userId);
    List<MonitoredAddressEntity> findByBlockchainIgnoreCaseAndIsActiveTrue(String blockchain);
    boolean existsByBlockchainIgnoreCaseAndAddressIgnoreCase(String blockchain, String address);
}
