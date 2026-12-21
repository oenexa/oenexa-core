package org.oenexa.wallet.repository;

import org.oenexa.wallet.entity.SupportedAssetNetworkEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportedAssetNetworkRepository extends JpaRepository<SupportedAssetNetworkEntity, Long> {

    List<SupportedAssetNetworkEntity> findByEnabledTrue();

    Optional<SupportedAssetNetworkEntity> findByCurrencyCodeIgnoreCaseAndBlockchainCodeIgnoreCaseAndEnabledTrue(
            String currencyCode,
            String blockchainCode
    );

    List<SupportedAssetNetworkEntity> findByBlockchainCodeIgnoreCaseAndEnabledTrue(String blockchainCode);
}
