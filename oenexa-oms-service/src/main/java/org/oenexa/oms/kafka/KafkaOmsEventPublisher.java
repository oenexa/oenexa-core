package org.oenexa.oms.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.oms.entity.OmsOrderEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Component
@Profile("!test")
public class KafkaOmsEventPublisher implements OmsEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaOmsEventPublisher.class);
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public KafkaOmsEventPublisher(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publishOrderCreated(OmsOrderEntity order) {
        publish(EventTopics.OMS_ORDER_CREATED, order.getId(), buildPayload(order));
    }

    @Override
    public void publishOrderRouted(OmsOrderEntity order) {
        publish(EventTopics.OMS_ORDER_ROUTED, order.getId(), buildPayload(order));
    }

    @Override
    public void publishOrderPartiallyFilled(OmsOrderEntity order) {
        publish(EventTopics.OMS_ORDER_PARTIALLY_FILLED, order.getId(), buildPayload(order));
    }

    @Override
    public void publishOrderFilled(OmsOrderEntity order) {
        publish(EventTopics.OMS_ORDER_FILLED, order.getId(), buildPayload(order));
    }

    @Override
    public void publishOrderCancelled(OmsOrderEntity order) {
        publish(EventTopics.OMS_ORDER_CANCELLED, order.getId(), buildPayload(order));
    }

    @Override
    public void publishOrderFailed(OmsOrderEntity order, String reason) {
        Map<String, Object> payload = buildPayload(order);
        payload.put("failureReason", reason);
        publish(EventTopics.OMS_ORDER_FAILED, order.getId(), payload);
    }

    private Map<String, Object> buildPayload(OmsOrderEntity o) {
        Map<String, Object> map = new HashMap<>();
        map.put("orderId", o.getId());
        map.put("clientOrderId", o.getClientOrderId());
        map.put("userId", o.getUserId());
        map.put("symbol", o.getSymbol());
        map.put("side", o.getSide().name());
        map.put("orderType", o.getOrderType().name());
        map.put("status", o.getStatus().name());
        map.put("price", o.getPrice() != null ? o.getPrice().toPlainString() : null);
        map.put("quantity", o.getQuantity().toPlainString());
        map.put("executedQuantity", o.getExecutedQuantity().toPlainString());
        map.put("remainingQuantity", o.getRemainingQuantity().toPlainString());
        map.put("executedVwap", o.getExecutedVwap() != null ? o.getExecutedVwap().toPlainString() : null);
        map.put("totalFees", o.getTotalFees().toPlainString());
        map.put("lockedAmount", o.getLockedAmount().toPlainString());
        map.put("lockedCurrency", o.getLockedCurrency());
        return map;
    }

    private void publish(String eventType, String entityId, Object payload) {
        try {
            PlatformEvent event = PlatformEvent.create(
                "oenexa-oms-service",
                entityId,
                UUID.randomUUID().toString(),
                eventType,
                payload
            );
            String message = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(EventTopics.TOPIC_OMS_ORDER_EVENTS, entityId, message);
            log.info("Published {} event for orderId {}", eventType, entityId);
        } catch (Exception e) {
            log.error("Failed to publish {} event for {}: {}", eventType, entityId, e.getMessage(), e);
        }
    }
}
