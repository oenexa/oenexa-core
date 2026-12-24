package org.oenexa.wallet.kafka.consumer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.oenexa.common.event.EventTopics;
import org.oenexa.wallet.service.UserWalletProvisioningService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

@Service
public class KycApprovedEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(KycApprovedEventConsumer.class);

    private final UserWalletProvisioningService userWalletProvisioningService;
    private final ObjectMapper objectMapper;

    public KycApprovedEventConsumer(UserWalletProvisioningService userWalletProvisioningService,
                                    @Autowired(required = false) ObjectMapper objectMapper) {
        this.userWalletProvisioningService = userWalletProvisioningService;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper().registerModule(new JavaTimeModule());
    }

    @KafkaListener(topics = {EventTopics.TOPIC_KYC_EVENTS, EventTopics.KYC_APPROVED},
                   groupId = "${oenexa.kafka.wallet.kyc-provision-group:oenexa-wallet-kyc-provision-group}")
    public void handleKycApproved(String message) {
        log.info("Received KYC Approved event for wallet provisioning: {}", message);
        try {
            JsonNode root = objectMapper.readTree(message);
            Long userId = null;

            if (root.has("userId") && !root.get("userId").isNull()) {
                userId = root.get("userId").asLong();
            } else if (root.has("customerId") && !root.get("customerId").isNull()) {
                try {
                    userId = Long.parseLong(root.get("customerId").asText());
                } catch (NumberFormatException ignored) {
                }
            } else if (root.has("payload") && root.get("payload").has("userId")) {
                userId = root.get("payload").get("userId").asLong();
            }

            if (userId != null && userId > 0) {
                log.info("Auto-provisioning dedicated multi-coin wallets for user ID={}", userId);
                userWalletProvisioningService.provisionUserWallets(userId);
            } else {
                log.warn("Could not extract valid userId from KYC approved event: {}", message);
            }
        } catch (Exception e) {
            log.error("Failed to process KYC approved event for wallet provisioning: {}", e.getMessage(), e);
        }
    }
}
