package org.oenexa.asset.repository;

import org.oenexa.asset.entity.AssetHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AssetHistoryRepository extends JpaRepository<AssetHistoryEntity, Long> {
    List<AssetHistoryEntity> findBySymbolIgnoreCaseOrderByTimestampDesc(String symbol);
    List<AssetHistoryEntity> findTop50ByOrderByTimestampDesc();
}
