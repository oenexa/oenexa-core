package org.oenexa.asset.repository;

import org.oenexa.asset.entity.AssetRankingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AssetRankingRepository extends JpaRepository<AssetRankingEntity, Long> {
    List<AssetRankingEntity> findBySymbolIgnoreCase(String symbol);
    List<AssetRankingEntity> findByRankTypeOrderByRankPositionAsc(String rankType);
}
