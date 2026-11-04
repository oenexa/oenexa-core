package org.oenexa.kyc.repository;

import org.oenexa.kyc.entity.SourceOfFundsEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface SourceOfFundsRepository extends JpaRepository<SourceOfFundsEntity, Long> {
    List<SourceOfFundsEntity> findByCustomerId(UUID customerId);
}
