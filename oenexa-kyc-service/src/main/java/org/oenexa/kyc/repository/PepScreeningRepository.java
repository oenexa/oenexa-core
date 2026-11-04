package org.oenexa.kyc.repository;

import org.oenexa.kyc.entity.PepScreeningEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface PepScreeningRepository extends JpaRepository<PepScreeningEntity, Long> {
    List<PepScreeningEntity> findByCustomerId(UUID customerId);
}
