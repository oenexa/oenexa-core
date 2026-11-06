package org.oenexa.compliance.kafka;

import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class CaseManagementEventPublisherImpl implements CaseManagementEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(CaseManagementEventPublisherImpl.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public CaseManagementEventPublisherImpl(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public void publishCaseCreated(PlatformEvent event) {
        log.info("Publishing compliance case created event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.COMPLIANCE_CASE_CREATED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for case created: {}", e.getMessage());
        }
    }

    @Override
    public void publishCaseStatusChanged(PlatformEvent event) {
        log.info("Publishing compliance case status changed event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.COMPLIANCE_CASE_STATUS_CHANGED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for case status changed: {}", e.getMessage());
        }
    }

    @Override
    public void publishCaseEscalated(PlatformEvent event) {
        log.warn("Publishing compliance case escalated event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.COMPLIANCE_CASE_ESCALATED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for case escalated: {}", e.getMessage());
        }
    }

    @Override
    public void publishEvidenceAttached(PlatformEvent event) {
        log.info("Publishing compliance case evidence attached event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.COMPLIANCE_CASE_EVIDENCE_ATTACHED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for evidence attached: {}", e.getMessage());
        }
    }

    @Override
    public void publishCaseClosed(PlatformEvent event) {
        log.info("Publishing compliance case closed event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.COMPLIANCE_CASE_CLOSED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for case closed: {}", e.getMessage());
        }
    }
}
