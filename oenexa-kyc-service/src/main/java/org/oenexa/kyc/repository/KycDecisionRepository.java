package org.oenexa.kyc.repository;

import org.oenexa.kyc.entity.KycDecisionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface KycDecisionRepository extends JpaRepository<KycDecisionEntity, Long> {
    Optional<KycDecisionEntity> findTopByCustomerIdOrderByCreatedAtDesc(UUID customerId);
    List<KycDecisionEntity> findByCustomerId(UUID customerId);
}
