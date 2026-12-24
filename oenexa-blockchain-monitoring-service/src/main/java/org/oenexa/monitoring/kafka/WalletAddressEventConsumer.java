package org.oenexa.monitoring.kafka;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.common.event.EventTopics;
import org.oenexa.monitoring.dto.RegisterMonitoredAddressRequest;
import org.oenexa.monitoring.service.DepositProcessingService;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@Profile("!test")
@RequiredArgsConstructor
@Slf4j
public class WalletAddressEventConsumer {

    private final DepositProcessingService depositService;
    private final ObjectMapper objectMapper;

    @KafkaListener(topics = {EventTopics.WALLET_ADDRESS_GENERATED, "wallet.address.generated", "wallet.assigned"},
                   groupId = "${oenexa.kafka.monitoring.address-watcher-group:oenexa-monitoring-address-watcher-group}")
    public void handleAddressGenerated(String message) {
        log.info("Received wallet address event for blockchain monitoring: {}", message);
        try {
            JsonNode root = objectMapper.readTree(message);
            JsonNode payload = root.has("payload") ? root.get("payload") : root;

            Long userId = payload.has("userId") ? payload.get("userId").asLong() : null;
            Long walletId = payload.has("walletId") ? payload.get("walletId").asLong() : null;
            String blockchain = payload.has("blockchain") ? payload.get("blockchain").asText() :
                    (payload.has("network") ? payload.get("network").asText() : null);
            String currency = payload.has("currency") ? payload.get("currency").asText() :
                    (payload.has("asset") ? payload.get("asset").asText() : null);
            String address = payload.has("address") ? payload.get("address").asText() : null;
            String memoTag = payload.has("memoTag") ? payload.get("memoTag").asText() : null;

            if (userId != null && blockchain != null && currency != null && address != null) {
                depositService.registerAddress(RegisterMonitoredAddressRequest.builder()
                        .userId(userId)
                        .walletId(walletId)
                        .blockchain(blockchain)
                        .currency(currency)
                        .address(address)
                        .memoTag(memoTag)
                        .build());
                log.info("Successfully registered monitored address: {} on {} for user {}", address, blockchain, userId);
            }
        } catch (Exception e) {
            log.error("Failed to process wallet address event in monitoring: {}", e.getMessage(), e);
        }
    }
}
