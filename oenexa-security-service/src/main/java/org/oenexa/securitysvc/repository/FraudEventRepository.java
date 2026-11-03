package org.oenexa.securitysvc.repository;

import org.oenexa.securitysvc.entity.FraudEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface FraudEventRepository extends JpaRepository<FraudEventEntity, Long> {
}
