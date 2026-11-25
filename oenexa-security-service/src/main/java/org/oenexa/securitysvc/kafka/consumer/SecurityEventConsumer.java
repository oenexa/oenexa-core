package org.oenexa.securitysvc.kafka.consumer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.securitysvc.service.FraudDetectionService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * Ingests asynchronous platform security telemetry events from Kafka and persists normalized alerts.
 */
@Slf4j
@Component
public class SecurityEventConsumer {

    private final FraudDetectionService fraudDetectionService;
    private final ObjectMapper objectMapper;

    public SecurityEventConsumer(FraudDetectionService fraudDetectionService) {
        this(fraudDetectionService, new ObjectMapper());
    }

    public SecurityEventConsumer(FraudDetectionService fraudDetectionService, ObjectMapper objectMapper) {
        this.fraudDetectionService = Objects.requireNonNull(fraudDetectionService, "fraudDetectionService is required");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper is required");
    }

    @KafkaListener(
            topics = "${oenexa.kafka.topics.security-events:oenexa.security.events}",
            groupId = "${spring.kafka.consumer.group-id:oenexa-security-service-group}"
    )
    public void consumeSecurityEvent(String payload) {
        if (payload == null || payload.isBlank()) {
            log.warn("Received empty security telemetry payload; skipping");
            return;
        }
        try {
            JsonNode root = objectMapper.readTree(payload);
            String userId = textOrDefault(root, "userId", "anonymous");
            String eventType = textOrDefault(root, "eventType", "SECURITY_TELEMETRY");
            String ipAddress = textOrNull(root, "ipAddress");
            String deviceId = textOrNull(root, "deviceId");
            fraudDetectionService.recordSecurityEvent(userId, eventType, ipAddress, deviceId);
        } catch (Exception ex) {
            log.error("Failed to process inbound security event payload: {}", ex.getMessage());
        }
    }

    private static String textOrDefault(JsonNode node, String field, String fallback) {
        JsonNode child = node.get(field);
        return (child != null && !child.isNull() && !child.asText().isBlank()) ? child.asText() : fallback;
    }

    private static String textOrNull(JsonNode node, String field) {
        JsonNode child = node.get(field);
        return (child != null && !child.isNull()) ? child.asText() : null;
    }
}
