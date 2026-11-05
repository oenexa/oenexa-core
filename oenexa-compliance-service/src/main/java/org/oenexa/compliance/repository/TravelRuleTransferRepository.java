package org.oenexa.compliance.repository;

import org.oenexa.compliance.entity.TravelRuleTransferEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TravelRuleTransferRepository extends JpaRepository<TravelRuleTransferEntity, Long> {
    Optional<TravelRuleTransferEntity> findByTransferId(String transferId);
    Optional<TravelRuleTransferEntity> findByTransactionHash(String transactionHash);
    List<TravelRuleTransferEntity> findByOriginatorCustomerId(String customerId);
}
