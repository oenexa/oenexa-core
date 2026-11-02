package org.oenexa.wallet.repository;

import org.oenexa.wallet.entity.WalletBalanceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface WalletBalanceRepository extends JpaRepository<WalletBalanceEntity, Long> {
    Optional<WalletBalanceEntity> findByWalletId(Long walletId);
}
