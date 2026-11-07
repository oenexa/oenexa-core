package org.oenexa.ledger.repository;

import org.oenexa.ledger.entity.LedgerJournalEntity;
import org.oenexa.ledger.entity.LedgerJournalEntity.JournalTransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LedgerJournalRepository extends JpaRepository<LedgerJournalEntity, Long> {
    Optional<LedgerJournalEntity> findByJournalUuid(String journalUuid);
    List<LedgerJournalEntity> findByReferenceIdAndReferenceType(String referenceId, String referenceType);
    List<LedgerJournalEntity> findByCurrency(String currency);
    List<LedgerJournalEntity> findByTransactionType(JournalTransactionType transactionType);
}
