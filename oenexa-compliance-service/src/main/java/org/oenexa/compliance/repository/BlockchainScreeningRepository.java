package org.oenexa.compliance.repository;

import org.oenexa.compliance.entity.BlockchainScreeningEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BlockchainScreeningRepository extends JpaRepository<BlockchainScreeningEntity, Long> {
    Optional<BlockchainScreeningEntity> findByWalletAddressAndNetwork(String walletAddress, String network);
    Optional<BlockchainScreeningEntity> findTopByWalletAddressOrderByCreatedAtDesc(String walletAddress);
    List<BlockchainScreeningEntity> findByWalletAddress(String walletAddress);
}
