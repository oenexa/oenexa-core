package org.oenexa.liquidity.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.liquidity.dto.LiquidityExecutionResult;
import org.oenexa.liquidity.dto.RouteEstimateResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Profile("!test")
public class KafkaLiquidityEventPublisher implements LiquidityEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaLiquidityEventPublisher.class);
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public KafkaLiquidityEventPublisher(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publishOrderRouted(RouteEstimateResponse route) {
        publish(EventTopics.LIQUIDITY_ORDER_ROUTED, route.routeId(), route);
    }

    @Override
    public void publishOrderExecuted(LiquidityExecutionResult result) {
        publish(EventTopics.LIQUIDITY_ORDER_EXECUTED, result.clientOrderId(), result);
    }

    private void publish(String eventType, String entityId, Object payload) {
        try {
            PlatformEvent event = PlatformEvent.create(
                "oenexa-liquidity-service",
                entityId,
                UUID.randomUUID().toString(),
                eventType,
                payload
            );
            String message = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(EventTopics.TOPIC_LIQUIDITY_EVENTS, entityId, message);
            log.info("Published {} event for entityId {}", eventType, entityId);
        } catch (Exception e) {
            log.error("Failed to publish {} event for {}: {}", eventType, entityId, e.getMessage(), e);
        }
    }
}
