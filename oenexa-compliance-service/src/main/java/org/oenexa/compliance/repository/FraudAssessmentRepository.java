package org.oenexa.compliance.repository;

import org.oenexa.compliance.entity.FraudAssessmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FraudAssessmentRepository extends JpaRepository<FraudAssessmentEntity, Long> {
    Optional<FraudAssessmentEntity> findByAssessmentId(String assessmentId);
    List<FraudAssessmentEntity> findByCustomerId(String customerId);
    Optional<FraudAssessmentEntity> findByTransactionId(String transactionId);
}
