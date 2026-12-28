package org.oenexa.exchange.messaging.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.trading.dto.ExchangeOrderResponseDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

@Component
@Profile("!test")
public class KafkaExchangeEventPublisher implements ExchangeEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaExchangeEventPublisher.class);
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public KafkaExchangeEventPublisher(
            ObjectProvider<KafkaTemplate<String, String>> kafkaTemplateProvider,
            ObjectProvider<ObjectMapper> objectMapperProvider
    ) {
        this.kafkaTemplate = kafkaTemplateProvider.getIfAvailable();
        this.objectMapper = objectMapperProvider.getIfAvailable(ObjectMapper::new);
    }

    @Override
    public void publishExchangeConnected(ExchangeId exchangeId, String accountLabel) {
        publish(EventTopics.EXCHANGE_CONNECTED, exchangeId.name(), Map.of(
            "exchangeId", exchangeId.name(),
            "accountLabel", accountLabel
        ));
    }

    @Override
    public void publishExchangeDisconnected(ExchangeId exchangeId, String reason) {
        publish(EventTopics.EXCHANGE_DISCONNECTED, exchangeId.name(), Map.of(
            "exchangeId", exchangeId.name(),
            "reason", reason
        ));
    }

    @Override
    public void publishOrderPlaced(ExchangeOrderResponseDto order) {
        publish(EventTopics.EXCHANGE_ORDER_PLACED, order.clientOrderId(), order);
    }

    @Override
    public void publishOrderFilled(ExchangeOrderResponseDto order) {
        publish(EventTopics.EXCHANGE_ORDER_FILLED, order.clientOrderId(), order);
    }

    @Override
    public void publishOrderCancelled(ExchangeOrderResponseDto order) {
        publish(EventTopics.EXCHANGE_ORDER_CANCELLED, order.clientOrderId(), order);
    }

    private void publish(String eventType, String entityId, Object payload) {
        if (kafkaTemplate == null) {
            log.debug("KafkaTemplate unavailable; skipping {} event for {}", eventType, entityId);
            return;
        }
        try {
            PlatformEvent event = PlatformEvent.create(
                "oenexa-exchange-integration-service",
                entityId,
                UUID.randomUUID().toString(),
                eventType,
                payload
            );
            String message = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(EventTopics.TOPIC_EXCHANGE_EVENTS, entityId, message);
            log.info("Published {} event for entityId {}", eventType, entityId);
        } catch (Exception e) {
            log.error("Failed to serialize or publish {} event for {}: {}", eventType, entityId, e.getMessage(), e);
        }
    }
}
