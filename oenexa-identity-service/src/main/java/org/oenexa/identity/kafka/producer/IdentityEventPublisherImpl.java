package org.oenexa.identity.kafka.producer;

import lombok.extern.slf4j.Slf4j;
import org.oenexa.common.event.PlatformEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class IdentityEventPublisherImpl implements IdentityEventPublisher {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public IdentityEventPublisherImpl(@Autowired(required = false) KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public void publish(String topic, PlatformEvent event) {
        if (kafkaTemplate != null) {
            try {
                kafkaTemplate.send(topic, event.customerId(), event);
                log.info("Published event {} to topic {}", event.eventType(), topic);
            } catch (Exception e) {
                log.warn("Failed to publish event to Kafka (continuing gracefully): {}", e.getMessage());
            }
        } else {
            log.info("KafkaTemplate unavailable. Event logged: {} on topic {}", event.eventType(), topic);
        }
    }
}
