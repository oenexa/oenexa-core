package org.oenexa.compliance.kafka;

import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class AmlEventPublisherImpl implements AmlEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(AmlEventPublisherImpl.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public AmlEventPublisherImpl(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public void publishAlertCreated(PlatformEvent event) {
        log.info("Publishing AML alert event to Kafka: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.AML_ALERT_CREATED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for AML alert: {}", e.getMessage());
        }
    }

    @Override
    public void publishSarFiled(PlatformEvent event) {
        log.info("Publishing SAR filed event to Kafka: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.SAR_FILED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for SAR report: {}", e.getMessage());
        }
    }
}
