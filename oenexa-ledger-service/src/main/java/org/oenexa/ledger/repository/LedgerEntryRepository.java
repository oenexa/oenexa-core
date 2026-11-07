package org.oenexa.ledger.repository;

import org.oenexa.ledger.entity.LedgerEntryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LedgerEntryRepository extends JpaRepository<LedgerEntryEntity, Long> {
    Optional<LedgerEntryEntity> findByEntryUuid(String entryUuid);
    List<LedgerEntryEntity> findByJournalId(Long journalId);
    List<LedgerEntryEntity> findByAccountId(Long accountId);
}
