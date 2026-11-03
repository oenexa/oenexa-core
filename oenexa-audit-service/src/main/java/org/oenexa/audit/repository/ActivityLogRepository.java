package org.oenexa.audit.repository;

import org.oenexa.audit.entity.ActivityLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ActivityLogRepository extends JpaRepository<ActivityLogEntity, Long> {
    Optional<ActivityLogEntity> findByUuid(String uuid);
    List<ActivityLogEntity> findByCorrelationId(String correlationId);
    List<ActivityLogEntity> findByUserId(Long userId);
}
