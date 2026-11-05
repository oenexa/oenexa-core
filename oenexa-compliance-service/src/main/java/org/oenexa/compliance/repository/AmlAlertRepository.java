package org.oenexa.compliance.repository;

import org.oenexa.common.constant.AmlPatternType;
import org.oenexa.compliance.entity.AmlAlertEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AmlAlertRepository extends JpaRepository<AmlAlertEntity, Long> {
    Optional<AmlAlertEntity> findByAlertId(String alertId);
    List<AmlAlertEntity> findByCustomerId(String customerId);
    List<AmlAlertEntity> findByStatus(String status);
    List<AmlAlertEntity> findBySeverity(String severity);
    List<AmlAlertEntity> findByPatternType(AmlPatternType patternType);
    List<AmlAlertEntity> findByCustomerIdAndStatus(String customerId, String status);
}
