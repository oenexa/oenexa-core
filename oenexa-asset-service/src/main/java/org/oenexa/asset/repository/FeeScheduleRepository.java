package org.oenexa.asset.repository;

import org.oenexa.asset.entity.FeeScheduleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FeeScheduleRepository extends JpaRepository<FeeScheduleEntity, Long> {
    List<FeeScheduleEntity> findByAssetId(Long assetId);
    Optional<FeeScheduleEntity> findByAssetIdAndTierIgnoreCase(Long assetId, String tier);
    Optional<FeeScheduleEntity> findByAssetIdAndNetworkIdAndTierIgnoreCase(Long assetId, Long networkId, String tier);
}
