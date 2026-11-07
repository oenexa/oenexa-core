package org.oenexa.ledger.repository;

import org.oenexa.ledger.entity.LedgerAccountEntity;
import org.oenexa.ledger.entity.LedgerAccountEntity.AccountType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LedgerAccountRepository extends JpaRepository<LedgerAccountEntity, Long> {
    Optional<LedgerAccountEntity> findByAccountUuid(String accountUuid);
    List<LedgerAccountEntity> findByUserId(Long userId);
    List<LedgerAccountEntity> findByUserIdAndCurrency(Long userId, String currency);
    Optional<LedgerAccountEntity> findByUserIdAndAccountTypeAndCurrency(Long userId, AccountType accountType, String currency);
    Optional<LedgerAccountEntity> findByUserIdIsNullAndAccountTypeAndCurrency(AccountType accountType, String currency);
    List<LedgerAccountEntity> findByCurrency(String currency);
}
