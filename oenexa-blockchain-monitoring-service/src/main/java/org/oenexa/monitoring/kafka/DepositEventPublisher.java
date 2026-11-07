package org.oenexa.monitoring.kafka;

import org.oenexa.monitoring.dto.DepositEventPayload;
import org.oenexa.monitoring.entity.BlockchainDepositEntity;

public interface DepositEventPublisher {
    void publishDepositDetected(BlockchainDepositEntity deposit);
    void publishDepositPending(BlockchainDepositEntity deposit);
    void publishDepositConfirmed(BlockchainDepositEntity deposit);
    void publishDepositFailed(BlockchainDepositEntity deposit, String reason);
}
