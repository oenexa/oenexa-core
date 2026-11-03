package org.oenexa.notification.kafka.consumer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.notification.dto.SendNotificationRequest;
import org.oenexa.notification.dto.SendNotificationResponse;
import org.oenexa.notification.service.NotificationService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventConsumer {

    private final NotificationService notificationService;

    public NotificationEventConsumer() {
        this.notificationService = null;
    }

    @KafkaListener(
            topics = "${oenexa.kafka.topics.notifications:oenexa.notifications.inbound}",
            groupId = "${spring.kafka.consumer.group-id:oenexa-notification-service-group}"
    )
    public SendNotificationResponse consumeNotificationEvent(SendNotificationRequest request) {
        log.info("Received Kafka notification event for recipient: {}", request != null ? request.getRecipient() : "null");
        if (notificationService == null || request == null) {
            log.warn("NotificationService or Request is null, skipping event processing");
            return null;
        }
        try {
            return notificationService.sendNotification(request);
        } catch (Exception ex) {
            log.error("Failed to process inbound Kafka notification event: {}", ex.getMessage(), ex);
            return null;
        }
    }
}
