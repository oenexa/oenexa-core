package org.oenexa.kyc.repository;

import org.oenexa.kyc.entity.KycTrustAssessmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface KycTrustAssessmentRepository extends JpaRepository<KycTrustAssessmentEntity, Long> {
    Optional<KycTrustAssessmentEntity> findTopByCustomerIdOrderByCreatedAtDesc(UUID customerId);
    List<KycTrustAssessmentEntity> findByCustomerId(UUID customerId);
}
