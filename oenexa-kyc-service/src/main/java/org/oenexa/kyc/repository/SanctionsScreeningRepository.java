package org.oenexa.kyc.repository;

import org.oenexa.kyc.entity.SanctionsScreeningEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SanctionsScreeningRepository extends JpaRepository<SanctionsScreeningEntity, Long> {
    List<SanctionsScreeningEntity> findByCustomerId(UUID customerId);
}
