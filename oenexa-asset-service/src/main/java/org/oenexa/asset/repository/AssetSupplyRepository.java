package org.oenexa.asset.repository;

import org.oenexa.asset.entity.AssetSupplyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AssetSupplyRepository extends JpaRepository<AssetSupplyEntity, Long> {
    Optional<AssetSupplyEntity> findBySymbolIgnoreCase(String symbol);
}
