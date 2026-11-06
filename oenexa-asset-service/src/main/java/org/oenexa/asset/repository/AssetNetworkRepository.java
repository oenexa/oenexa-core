package org.oenexa.asset.repository;

import org.oenexa.asset.entity.AssetNetworkEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AssetNetworkRepository extends JpaRepository<AssetNetworkEntity, Long> {
    List<AssetNetworkEntity> findByAssetId(Long assetId);
    Optional<AssetNetworkEntity> findByAssetIdAndBlockchainIgnoreCase(Long assetId, String blockchain);
    List<AssetNetworkEntity> findByBlockchainIgnoreCase(String blockchain);
}
