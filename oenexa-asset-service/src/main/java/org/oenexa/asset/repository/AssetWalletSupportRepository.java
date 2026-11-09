package org.oenexa.asset.repository;

import org.oenexa.asset.entity.AssetWalletSupportEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AssetWalletSupportRepository extends JpaRepository<AssetWalletSupportEntity, Long> {
    List<AssetWalletSupportEntity> findBySymbolIgnoreCase(String symbol);
    Optional<AssetWalletSupportEntity> findBySymbolIgnoreCaseAndNetworkIdIgnoreCase(String symbol, String networkId);
}
