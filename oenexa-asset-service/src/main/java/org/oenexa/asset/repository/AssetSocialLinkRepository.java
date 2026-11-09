package org.oenexa.asset.repository;

import org.oenexa.asset.entity.AssetSocialLinkEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AssetSocialLinkRepository extends JpaRepository<AssetSocialLinkEntity, Long> {
    List<AssetSocialLinkEntity> findBySymbolIgnoreCase(String symbol);
}
