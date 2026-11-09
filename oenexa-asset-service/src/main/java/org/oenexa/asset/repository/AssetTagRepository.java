package org.oenexa.asset.repository;

import org.oenexa.asset.entity.AssetTagEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AssetTagRepository extends JpaRepository<AssetTagEntity, Long> {
    List<AssetTagEntity> findBySymbolIgnoreCase(String symbol);
    List<AssetTagEntity> findByTagNameIgnoreCase(String tagName);
    boolean existsBySymbolIgnoreCaseAndTagNameIgnoreCase(String symbol, String tagName);
}
