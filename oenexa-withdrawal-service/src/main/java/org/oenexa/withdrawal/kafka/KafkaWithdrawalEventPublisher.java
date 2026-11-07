package org.oenexa.withdrawal.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.withdrawal.dto.WithdrawalResponseDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@Profile("!test")
public class KafkaWithdrawalEventPublisher implements WithdrawalEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaWithdrawalEventPublisher.class);
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public KafkaWithdrawalEventPublisher(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publishWithdrawalRequested(WithdrawalResponseDto withdrawal) {
        publish(EventTopics.WITHDRAWAL_REQUESTED, withdrawal.id(), withdrawal);
    }

    @Override
    public void publishWithdrawalApproved(WithdrawalResponseDto withdrawal) {
        publish(EventTopics.WITHDRAWAL_APPROVED, withdrawal.id(), withdrawal);
    }

    @Override
    public void publishWithdrawalBroadcasted(WithdrawalResponseDto withdrawal) {
        publish(EventTopics.WITHDRAWAL_BROADCASTED, withdrawal.id(), withdrawal);
    }

    @Override
    public void publishWithdrawalCompleted(WithdrawalResponseDto withdrawal) {
        publish(EventTopics.WITHDRAWAL_CONFIRMED, withdrawal.id(), withdrawal);
    }

    @Override
    public void publishWithdrawalRejected(WithdrawalResponseDto withdrawal) {
        publish(EventTopics.WITHDRAWAL_REJECTED, withdrawal.id(), withdrawal);
    }

    private void publish(String eventType, String entityId, Object payload) {
        try {
            PlatformEvent event = PlatformEvent.create(
                "oenexa-withdrawal-service",
                entityId,
                UUID.randomUUID().toString(),
                eventType,
                payload
            );
            String message = objectMapper.writeValueAsString(event);
            kafkaTemplate.send(EventTopics.TOPIC_WITHDRAWAL_EVENTS, entityId, message);
            log.info("Published {} event for entityId {}", eventType, entityId);
        } catch (Exception e) {
            log.error("Failed to publish {} event for {}: {}", eventType, entityId, e.getMessage(), e);
        }
    }
}
