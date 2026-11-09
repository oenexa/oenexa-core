package org.oenexa.asset.repository;

import org.oenexa.asset.entity.BlockchainNetworkEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BlockchainNetworkRepository extends JpaRepository<BlockchainNetworkEntity, Long> {
    Optional<BlockchainNetworkEntity> findByNetworkIdIgnoreCase(String networkId);
    List<BlockchainNetworkEntity> findByIsActiveTrue();
}
