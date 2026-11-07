package org.oenexa.monitoring.repository;

import org.oenexa.monitoring.entity.BlockchainDepositEntity;
import org.oenexa.monitoring.entity.DepositStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BlockchainDepositRepository extends JpaRepository<BlockchainDepositEntity, Long> {
    Optional<BlockchainDepositEntity> findByDepositId(String depositId);
    Optional<BlockchainDepositEntity> findByTxHashIgnoreCase(String txHash);
    Optional<BlockchainDepositEntity> findByTxHashIgnoreCaseAndBlockchainIgnoreCaseAndDestinationAddressIgnoreCase(
            String txHash, String blockchain, String destinationAddress);
    List<BlockchainDepositEntity> findByUserId(Long userId);
    List<BlockchainDepositEntity> findByStatus(DepositStatus status);
    List<BlockchainDepositEntity> findByBlockchainIgnoreCaseAndStatus(String blockchain, DepositStatus status);
}
