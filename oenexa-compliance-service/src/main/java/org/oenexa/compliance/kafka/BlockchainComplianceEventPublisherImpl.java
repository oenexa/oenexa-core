package org.oenexa.compliance.kafka;

import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class BlockchainComplianceEventPublisherImpl implements BlockchainComplianceEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(BlockchainComplianceEventPublisherImpl.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public BlockchainComplianceEventPublisherImpl(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public void publishWalletScreened(PlatformEvent event) {
        log.info("Publishing blockchain wallet screened event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.BLOCKCHAIN_WALLET_SCREENED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for wallet screened: {}", e.getMessage());
        }
    }

    @Override
    public void publishSanctionExposure(PlatformEvent event) {
        log.warn("Publishing blockchain sanction exposure detected event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.BLOCKCHAIN_SANCTION_DETECTED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for sanction exposure: {}", e.getMessage());
        }
    }

    @Override
    public void publishTravelRuleInitiated(PlatformEvent event) {
        log.info("Publishing travel rule initiated event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.TRAVEL_RULE_INITIATED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for travel rule initiated: {}", e.getMessage());
        }
    }

    @Override
    public void publishTravelRuleCompleted(PlatformEvent event) {
        log.info("Publishing travel rule completed event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.TRAVEL_RULE_COMPLETED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for travel rule completed: {}", e.getMessage());
        }
    }
}
