package org.oenexa.settlement.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.settlement.dto.SettlementResponseDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

@Component
@Profile("!test")
public class KafkaSettlementEventPublisher implements SettlementEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaSettlementEventPublisher.class);
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public KafkaSettlementEventPublisher(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publishSettlementStarted(String tradeId, String orderId) {
        publish(EventTopics.SETTLEMENT_STARTED, tradeId, Map.of(
            "tradeId", tradeId,
            "orderId", orderId
        ));
    }

    @Override
    public void publishSettlementCompleted(SettlementResponseDto settlement) {
        publish(EventTopics.SETTLEMENT_COMPLETED, settlement.tradeId(), settlement);
    }

    private void publish(String eventType, String entityId, Object payload) {
        try {
            PlatformEvent event = PlatformEvent.create(
                "oenexa-settlement-service",
                entityId,
                UUID.randomUUID().toString(),
                eventType,
                payload
            );
            String message = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(EventTopics.TOPIC_SETTLEMENT_EVENTS, entityId, message);
            log.info("Published {} event for entityId {}", eventType, entityId);
        } catch (Exception e) {
            log.error("Failed to publish {} event for {}: {}", eventType, entityId, e.getMessage(), e);
        }
    }
}
