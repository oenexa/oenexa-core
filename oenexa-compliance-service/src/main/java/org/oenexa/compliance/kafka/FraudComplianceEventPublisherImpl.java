package org.oenexa.compliance.kafka;

import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class FraudComplianceEventPublisherImpl implements FraudComplianceEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(FraudComplianceEventPublisherImpl.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public FraudComplianceEventPublisherImpl(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public void publishFraudEvaluated(PlatformEvent event) {
        log.info("Publishing fraud evaluated event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.FRAUD_EVALUATED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for fraud evaluated: {}", e.getMessage());
        }
    }

    @Override
    public void publishHighRiskDetected(PlatformEvent event) {
        log.warn("Publishing fraud high-risk detected event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.FRAUD_HIGH_RISK_DETECTED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for high-risk detected: {}", e.getMessage());
        }
    }

    @Override
    public void publishActionTriggered(PlatformEvent event) {
        log.info("Publishing fraud action triggered event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.FRAUD_ACTION_TRIGGERED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for fraud action triggered: {}", e.getMessage());
        }
    }
}
