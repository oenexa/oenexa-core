package org.oenexa.asset.repository;

import org.oenexa.asset.entity.AssetEntity;
import org.oenexa.asset.entity.AssetStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AssetRepository extends JpaRepository<AssetEntity, Long> {
    Optional<AssetEntity> findBySymbol(String symbol);
    Optional<AssetEntity> findBySymbolIgnoreCase(String symbol);
    List<AssetEntity> findByTradingStatus(AssetStatus tradingStatus);
    boolean existsBySymbolIgnoreCase(String symbol);
}
