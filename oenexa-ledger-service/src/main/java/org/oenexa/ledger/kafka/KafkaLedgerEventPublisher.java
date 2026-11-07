package org.oenexa.ledger.kafka;

import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class KafkaLedgerEventPublisher implements LedgerEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaLedgerEventPublisher.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public KafkaLedgerEventPublisher(@Autowired(required = false) KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public void publishLedgerEvent(String eventType, PlatformEvent event) {
        log.info("Publishing ledger event type={} correlationId={}", eventType, event != null ? event.correlationId() : null);
        if (kafkaTemplate == null || event == null) {
            log.debug("KafkaTemplate is null or event is null; skipping Kafka dispatch for {}", eventType);
            return;
        }

        try {
            kafkaTemplate.send(EventTopics.TOPIC_LEDGER_EVENTS, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Failed to dispatch ledger event {} to topic {}: {}", eventType, EventTopics.TOPIC_LEDGER_EVENTS, e.getMessage());
        }
    }
}
