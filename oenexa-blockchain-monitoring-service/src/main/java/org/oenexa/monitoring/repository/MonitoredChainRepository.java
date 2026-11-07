package org.oenexa.monitoring.repository;

import org.oenexa.monitoring.entity.MonitoredChainEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MonitoredChainRepository extends JpaRepository<MonitoredChainEntity, Long> {
    Optional<MonitoredChainEntity> findByBlockchainIgnoreCase(String blockchain);
    List<MonitoredChainEntity> findByIsActiveTrue();
    boolean existsByBlockchainIgnoreCase(String blockchain);
}
