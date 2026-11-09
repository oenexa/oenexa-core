package org.oenexa.asset.repository;

import org.oenexa.asset.entity.AssetContractEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AssetContractRepository extends JpaRepository<AssetContractEntity, Long> {
    List<AssetContractEntity> findBySymbolIgnoreCase(String symbol);
    List<AssetContractEntity> findByNetworkIdIgnoreCase(String networkId);
    Optional<AssetContractEntity> findBySymbolIgnoreCaseAndNetworkIdIgnoreCase(String symbol, String networkId);
    Optional<AssetContractEntity> findByContractAddressIgnoreCase(String contractAddress);
}
