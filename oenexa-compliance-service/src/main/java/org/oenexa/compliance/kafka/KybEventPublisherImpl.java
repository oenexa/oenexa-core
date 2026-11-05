package org.oenexa.compliance.kafka;

import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class KybEventPublisherImpl implements KybEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KybEventPublisherImpl.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public KybEventPublisherImpl(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public void publishKybVerified(PlatformEvent event) {
        log.info("Publishing KYB verified event to Kafka: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.KYB_VERIFIED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for KYB verified: {}", e.getMessage());
        }
    }

    @Override
    public void publishKybRejected(PlatformEvent event) {
        log.info("Publishing KYB rejected event to Kafka: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.KYB_REJECTED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for KYB rejected: {}", e.getMessage());
        }
    }

    @Override
    public void publishUboIdentified(PlatformEvent event) {
        log.info("Publishing UBO identified event to Kafka: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.UBO_IDENTIFIED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for UBO identified: {}", e.getMessage());
        }
    }
}
