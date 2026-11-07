package org.oenexa.monitoring.kafka;

import lombok.Getter;
import org.oenexa.monitoring.entity.BlockchainDepositEntity;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@Primary
@Getter
public class FakeDepositEventPublisher implements DepositEventPublisher {

    private final List<BlockchainDepositEntity> detectedEvents = new ArrayList<>();
    private final List<BlockchainDepositEntity> pendingEvents = new ArrayList<>();
    private final List<BlockchainDepositEntity> confirmedEvents = new ArrayList<>();
    private final List<BlockchainDepositEntity> failedEvents = new ArrayList<>();

    @Override
    public void publishDepositDetected(BlockchainDepositEntity deposit) {
        detectedEvents.add(deposit);
    }

    @Override
    public void publishDepositPending(BlockchainDepositEntity deposit) {
        pendingEvents.add(deposit);
    }

    @Override
    public void publishDepositConfirmed(BlockchainDepositEntity deposit) {
        confirmedEvents.add(deposit);
    }

    @Override
    public void publishDepositFailed(BlockchainDepositEntity deposit, String reason) {
        failedEvents.add(deposit);
    }

    public void clear() {
        detectedEvents.clear();
        pendingEvents.clear();
        confirmedEvents.clear();
        failedEvents.clear();
    }
}
