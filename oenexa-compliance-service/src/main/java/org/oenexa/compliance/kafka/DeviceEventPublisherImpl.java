package org.oenexa.compliance.kafka;

import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class DeviceEventPublisherImpl implements DeviceEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(DeviceEventPublisherImpl.class);

    private final KafkaTemplate<String, Object> kafkaTemplate;

    public DeviceEventPublisherImpl(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    public void publishTelemetryRecorded(PlatformEvent event) {
        log.info("Publishing device telemetry recorded event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.DEVICE_TELEMETRY_RECORDED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for device telemetry recorded: {}", e.getMessage());
        }
    }

    @Override
    public void publishImpossibleTravel(PlatformEvent event) {
        log.warn("Publishing impossible travel detected event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.DEVICE_IMPOSSIBLE_TRAVEL, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for impossible travel: {}", e.getMessage());
        }
    }

    @Override
    public void publishTamperingDetected(PlatformEvent event) {
        log.warn("Publishing device tampering detected event: {}", event.correlationId());
        try {
            kafkaTemplate.send(EventTopics.DEVICE_TAMPERING_DETECTED, event.customerId(), event);
        } catch (Exception e) {
            log.warn("Kafka publication failed for device tampering: {}", e.getMessage());
        }
    }
}
