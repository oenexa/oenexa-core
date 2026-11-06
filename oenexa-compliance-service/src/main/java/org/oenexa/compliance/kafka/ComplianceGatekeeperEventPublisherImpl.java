package org.oenexa.compliance.kafka;

import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class ComplianceGatekeeperEventPublisherImpl implements ComplianceGatekeeperEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(ComplianceGatekeeperEventPublisherImpl.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public ComplianceGatekeeperEventPublisherImpl(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public void publishGatekeeperEvaluated(PlatformEvent event) {
        log.info("Publishing gatekeeper evaluated event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.TOPIC_GATEKEEPER_EVENTS, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for gatekeeper evaluated: {}", e.getMessage());
        }
    }

    @Override
    public void publishAccessPermitted(PlatformEvent event) {
        log.info("Publishing gatekeeper access permitted event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.GATEKEEPER_ACCESS_PERMITTED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for gatekeeper access permitted: {}", e.getMessage());
        }
    }

    @Override
    public void publishAccessDenied(PlatformEvent event) {
        log.warn("Publishing gatekeeper access denied event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.GATEKEEPER_ACCESS_DENIED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for gatekeeper access denied: {}", e.getMessage());
        }
    }
}
