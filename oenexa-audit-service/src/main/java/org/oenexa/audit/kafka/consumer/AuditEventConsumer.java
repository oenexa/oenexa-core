package org.oenexa.audit.kafka.consumer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.audit.dto.ActivityLogResponse;
import org.oenexa.audit.dto.AuditLogResponse;
import org.oenexa.audit.dto.RecordActivityRequest;
import org.oenexa.audit.dto.RecordAuditRequest;
import org.oenexa.audit.service.AuditService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class AuditEventConsumer {

    private final AuditService auditService;

    public AuditEventConsumer() {
        this.auditService = null;
    }

    @KafkaListener(
            topics = "${oenexa.kafka.topics.audit:oenexa.audit.events}",
            groupId = "${spring.kafka.consumer.group-id:oenexa-audit-service-group}"
    )
    public AuditLogResponse consumeAuditEvent(RecordAuditRequest request) {
        log.info("Received Kafka audit event: {}", request != null ? request.getAction() : "null");
        if (auditService == null || request == null) {
            log.warn("AuditService or request is null, skipping");
            return null;
        }
        try {
            return auditService.recordAuditLog(request);
        } catch (Exception ex) {
            log.error("Failed to process audit event: {}", ex.getMessage(), ex);
            return null;
        }
    }

    @KafkaListener(
            topics = "${oenexa.kafka.topics.activity:oenexa.activity.events}",
            groupId = "${spring.kafka.consumer.group-id:oenexa-audit-service-group}"
    )
    public ActivityLogResponse consumeActivityEvent(RecordActivityRequest request) {
        log.info("Received Kafka activity event for user: {}", request != null ? request.getUserId() : "null");
        if (auditService == null || request == null) {
            log.warn("AuditService or request is null, skipping");
            return null;
        }
        try {
            return auditService.recordActivityLog(request);
        } catch (Exception ex) {
            log.error("Failed to process activity event: {}", ex.getMessage(), ex);
            return null;
        }
    }
}
