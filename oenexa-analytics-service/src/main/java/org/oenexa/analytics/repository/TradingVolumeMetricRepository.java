package org.oenexa.analytics.repository;

import org.oenexa.analytics.entity.TradingVolumeMetricEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TradingVolumeMetricRepository extends JpaRepository<TradingVolumeMetricEntity, Long> {
    Optional<TradingVolumeMetricEntity> findBySymbol(String symbol);
    List<TradingVolumeMetricEntity> findAllByOrderByVolume24hDesc();
}
