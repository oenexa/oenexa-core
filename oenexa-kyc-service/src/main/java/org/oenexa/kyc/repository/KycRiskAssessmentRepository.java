package org.oenexa.kyc.repository;

import org.oenexa.kyc.entity.KycRiskAssessmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface KycRiskAssessmentRepository extends JpaRepository<KycRiskAssessmentEntity, Long> {
    Optional<KycRiskAssessmentEntity> findTopByCustomerIdOrderByCreatedAtDesc(UUID customerId);
    List<KycRiskAssessmentEntity> findByCustomerId(UUID customerId);
}
