package org.oenexa.asset.repository;

import org.oenexa.asset.entity.AssetMarketStatsEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AssetMarketStatsRepository extends JpaRepository<AssetMarketStatsEntity, Long> {
    Optional<AssetMarketStatsEntity> findBySymbolIgnoreCase(String symbol);
    List<AssetMarketStatsEntity> findAllByOrderByMarketCapRankAsc();
    List<AssetMarketStatsEntity> findTop20ByOrderByChange24hDesc();
    List<AssetMarketStatsEntity> findTop20ByOrderByChange24hAsc();
    List<AssetMarketStatsEntity> findTop20ByOrderByVolume24hDesc();
}
