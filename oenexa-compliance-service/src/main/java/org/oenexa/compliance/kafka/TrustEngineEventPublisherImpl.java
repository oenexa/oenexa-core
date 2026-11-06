package org.oenexa.compliance.kafka;

import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class TrustEngineEventPublisherImpl implements TrustEngineEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(TrustEngineEventPublisherImpl.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public TrustEngineEventPublisherImpl(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public void publishTrustEvaluated(PlatformEvent event) {
        log.info("Publishing trust evaluated event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.TOPIC_TRUST_EVENTS, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for trust evaluated: {}", e.getMessage());
        }
    }
}
