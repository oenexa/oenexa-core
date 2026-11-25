package org.oenexa.wallet.repository;

import org.oenexa.wallet.entity.WalletTransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WalletTransactionRepository extends JpaRepository<WalletTransactionEntity, Long> {
    List<WalletTransactionEntity> findByWalletIdOrderByCreatedAtDesc(Long walletId);
    List<WalletTransactionEntity> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<WalletTransactionEntity> findByUuid(String uuid);
    List<WalletTransactionEntity> findByReferenceId(String referenceId);
    boolean existsByReferenceIdIgnoreCase(String referenceId);
}
