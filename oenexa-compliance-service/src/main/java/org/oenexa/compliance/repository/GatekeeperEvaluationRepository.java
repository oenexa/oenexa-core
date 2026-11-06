package org.oenexa.compliance.repository;

import org.oenexa.compliance.entity.GatekeeperEvaluationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GatekeeperEvaluationRepository extends JpaRepository<GatekeeperEvaluationEntity, Long> {
    Optional<GatekeeperEvaluationEntity> findByEvaluationId(String evaluationId);
    List<GatekeeperEvaluationEntity> findByCustomerId(String customerId);
    List<GatekeeperEvaluationEntity> findByCustomerIdOrderByCreatedAtDesc(String customerId);
}
