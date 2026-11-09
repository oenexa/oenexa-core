package org.oenexa.asset.repository;

import org.oenexa.asset.entity.AssetExchangeListingEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AssetExchangeListingRepository extends JpaRepository<AssetExchangeListingEntity, Long> {
    List<AssetExchangeListingEntity> findBySymbolIgnoreCase(String symbol);
    List<AssetExchangeListingEntity> findByExchangeNameIgnoreCase(String exchangeName);
    List<AssetExchangeListingEntity> findBySymbolIgnoreCaseAndExchangeNameIgnoreCase(String symbol, String exchangeName);
}
