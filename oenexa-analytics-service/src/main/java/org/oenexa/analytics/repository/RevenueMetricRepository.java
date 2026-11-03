package org.oenexa.analytics.repository;

import org.oenexa.analytics.entity.RevenueMetricEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RevenueMetricRepository extends JpaRepository<RevenueMetricEntity, Long> {
    Optional<RevenueMetricEntity> findByPeriod(String period);
    Optional<RevenueMetricEntity> findTopByOrderByPeriodDesc();
}
