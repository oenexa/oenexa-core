package org.oenexa.monitoring.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.monitoring.entity.BlockchainDepositEntity;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Component
@Profile("!test")
@RequiredArgsConstructor
@Slf4j
public class KafkaDepositEventPublisher implements DepositEventPublisher {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public void publishDepositDetected(BlockchainDepositEntity deposit) {
        publish(EventTopics.DEPOSIT_DETECTED, buildPayload(deposit));
    }

    @Override
    public void publishDepositPending(BlockchainDepositEntity deposit) {
        publish(EventTopics.DEPOSIT_PENDING, buildPayload(deposit));
    }

    @Override
    public void publishDepositConfirmed(BlockchainDepositEntity deposit) {
        Map<String, Object> payload = buildPayload(deposit);
        // Publish deposit.confirmed event
        publish(EventTopics.DEPOSIT_CONFIRMED, payload);
        // Also publish wallet.deposit.completed for internal double-entry ledger & wallet credit
        publish(EventTopics.WALLET_DEPOSIT_COMPLETED, payload);
        // Publish balance.updated for real-time WebSocket push
        publish(EventTopics.BALANCE_UPDATED, payload);
    }

    @Override
    public void publishDepositFailed(BlockchainDepositEntity deposit, String reason) {
        Map<String, Object> payload = buildPayload(deposit);
        payload.put("failureReason", reason);
        publish(EventTopics.DEPOSIT_FAILED, payload);
    }

    private Map<String, Object> buildPayload(BlockchainDepositEntity d) {
        Map<String, Object> p = new HashMap<>();
        p.put("depositId", d.getDepositId());
        p.put("txHash", d.getTxHash());
        p.put("blockchain", d.getBlockchain());
        p.put("currency", d.getCurrency());
        p.put("amount", d.getAmount().toPlainString());
        p.put("senderAddress", d.getSenderAddress());
        p.put("destinationAddress", d.getDestinationAddress());
        p.put("memoTag", d.getMemoTag());
        p.put("userId", d.getUserId());
        p.put("walletId", d.getWalletId());
        p.put("blockNumber", d.getBlockNumber());
        p.put("confirmationCount", d.getConfirmationCount());
        p.put("requiredConfirmations", d.getRequiredConfirmations());
        p.put("status", d.getStatus().name());
        p.put("timestamp", Instant.now().toString());
        return p;
    }

    private void publish(String topic, Map<String, Object> payload) {
        try {
            String customerId = payload.get("userId") != null ? payload.get("userId").toString() : "SYSTEM";
            PlatformEvent event = PlatformEvent.create(
                    "oenexa-blockchain-monitoring-service",
                    customerId,
                    UUID.randomUUID().toString(),
                    topic,
                    payload
            );

            String message = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(topic, event.eventId(), message);
            log.info("Published {} event for txHash {}: {}", topic, payload.get("txHash"), message);
        } catch (Exception e) {
            log.error("Failed to publish {} event to Kafka: {}", topic, e.getMessage(), e);
        }
    }
}
