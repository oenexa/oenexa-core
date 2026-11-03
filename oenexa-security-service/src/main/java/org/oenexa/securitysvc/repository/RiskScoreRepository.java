package org.oenexa.securitysvc.repository;

import org.oenexa.securitysvc.entity.RiskScoreEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RiskScoreRepository extends JpaRepository<RiskScoreEntity, Long> {
}
