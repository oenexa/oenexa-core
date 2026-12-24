package org.oenexa.kyc.kafka.producer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

@Service
public class KycEventProducer {

    private static final Logger log = LoggerFactory.getLogger(KycEventProducer.class);

    @Value("${oenexa.kafka.topics.kyc-status-updated:kyc.status.updated}")
    private String kycStatusUpdatedTopic = "kyc.status.updated";

    @Value("${oenexa.kafka.topics.kyc-events:" + EventTopics.TOPIC_KYC_EVENTS + "}")
    private String kycEventsTopic = EventTopics.TOPIC_KYC_EVENTS;

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public KycEventProducer(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    public void publishKycStatusUpdated(KycStatusUpdatedEvent event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(kycStatusUpdatedTopic, event.userId().toString(), payload);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize KYC status updated event", e);
        }
    }

    public void publishKycPlatformEvent(String eventType, UUID customerId, Map<String, Object> payload) {
        try {
            PlatformEvent event = PlatformEvent.create(
                    "oenexa-kyc-service",
                    customerId.toString(),
                    UUID.randomUUID().toString(),
                    eventType,
                    payload
            );
            String message = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(kycEventsTopic, customerId.toString(), message);
        } catch (Exception e) {
            log.error("Failed to publish KYC platform event: {}", eventType, e);
        }
    }
}
