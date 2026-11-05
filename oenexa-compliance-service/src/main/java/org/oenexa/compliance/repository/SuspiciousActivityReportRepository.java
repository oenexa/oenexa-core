package org.oenexa.compliance.repository;

import org.oenexa.compliance.entity.SuspiciousActivityReportEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SuspiciousActivityReportRepository extends JpaRepository<SuspiciousActivityReportEntity, Long> {
    Optional<SuspiciousActivityReportEntity> findBySarId(String sarId);
    Optional<SuspiciousActivityReportEntity> findByAlertId(String alertId);
    List<SuspiciousActivityReportEntity> findByCustomerId(String customerId);
    List<SuspiciousActivityReportEntity> findByStatus(String status);
}
