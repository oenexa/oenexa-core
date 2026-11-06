package org.oenexa.wallet.repository;

import org.oenexa.wallet.entity.WalletAddressEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface WalletAddressRepository extends JpaRepository<WalletAddressEntity, Long> {
    List<WalletAddressEntity> findByWalletId(Long walletId);

    List<WalletAddressEntity> findByUserId(Long userId);

    List<WalletAddressEntity> findByUserIdAndCurrency(Long userId, String currency);

    Optional<WalletAddressEntity> findByUserIdAndCurrencyAndBlockchain(Long userId, String currency, String blockchain);

    Optional<WalletAddressEntity> findByWalletIdAndBlockchain(Long walletId, String blockchain);

    Optional<WalletAddressEntity> findByAddress(String address);

    Optional<WalletAddressEntity> findByAddressAndBlockchain(String address, String blockchain);
}
