package org.oenexa.audit.repository;

import org.oenexa.audit.entity.AuditEventType;
import org.oenexa.audit.entity.AuditLogEntity;
import org.oenexa.audit.entity.AuditSeverity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLogEntity, Long> {
    Optional<AuditLogEntity> findByUuid(String uuid);
    List<AuditLogEntity> findByCorrelationId(String correlationId);
    List<AuditLogEntity> findByUserId(Long userId);
    List<AuditLogEntity> findBySeverity(AuditSeverity severity);
    List<AuditLogEntity> findByEventType(AuditEventType eventType);
}
