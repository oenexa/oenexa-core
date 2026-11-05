package org.oenexa.compliance.repository;

import org.oenexa.compliance.entity.AmlTransactionSnapshotEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface AmlTransactionSnapshotRepository extends JpaRepository<AmlTransactionSnapshotEntity, Long> {
    Optional<AmlTransactionSnapshotEntity> findByTransactionId(String transactionId);
    List<AmlTransactionSnapshotEntity> findByCustomerId(String customerId);
    List<AmlTransactionSnapshotEntity> findByCustomerIdAndTransactionTimestampAfter(String customerId, LocalDateTime timestamp);
    List<AmlTransactionSnapshotEntity> findByCounterpartyId(String counterpartyId);
}
