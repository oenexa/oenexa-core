package org.oenexa.wallet.kafka;

import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class WalletEventPublisherImpl implements WalletEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(WalletEventPublisherImpl.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public WalletEventPublisherImpl(@Autowired(required = false) KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public void publishWalletEvent(String eventType, PlatformEvent event) {
        log.info("Publishing wallet event type={} correlationId={}", eventType, event != null ? event.correlationId() : null);
        if (kafkaTemplate == null || event == null) {
            log.debug("KafkaTemplate is null or event is null; skipping Kafka dispatch for {}", eventType);
            return;
        }

        try {
            kafkaTemplate.send(EventTopics.TOPIC_WALLET_EVENTS, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Failed to dispatch wallet event {} to topic {}: {}", eventType, EventTopics.TOPIC_WALLET_EVENTS, e.getMessage());
        }
    }
}
