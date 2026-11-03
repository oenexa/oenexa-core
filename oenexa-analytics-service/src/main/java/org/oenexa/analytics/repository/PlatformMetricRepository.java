package org.oenexa.analytics.repository;

import org.oenexa.analytics.entity.PlatformDailyMetricEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Optional;

@Repository
public interface PlatformMetricRepository extends JpaRepository<PlatformDailyMetricEntity, Long> {
    Optional<PlatformDailyMetricEntity> findTopByOrderByMetricDateDesc();
    Optional<PlatformDailyMetricEntity> findByMetricDate(LocalDate metricDate);
}
