package org.oenexa.wallet.repository;

import org.oenexa.wallet.entity.CustodyVaultEntity;
import org.oenexa.wallet.entity.CustodyVaultEntity.VaultType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CustodyVaultRepository extends JpaRepository<CustodyVaultEntity, Long> {
    List<CustodyVaultEntity> findByCurrency(String currency);
    List<CustodyVaultEntity> findByVaultType(VaultType vaultType);
    Optional<CustodyVaultEntity> findByVaultTypeAndCurrencyAndBlockchain(VaultType vaultType, String currency, String blockchain);
    Optional<CustodyVaultEntity> findByAddress(String address);
}
