package org.oenexa.notification.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.notification.dto.SendNotificationRequest;
import org.oenexa.notification.dto.SendNotificationResponse;
import org.oenexa.notification.entity.NotificationChannel;
import org.oenexa.notification.entity.NotificationStatus;
import org.oenexa.notification.provider.FallbackEmailProvider;
import org.oenexa.notification.provider.FallbackSmsProvider;
import org.oenexa.notification.provider.PrimaryEmailProvider;
import org.oenexa.notification.provider.PrimarySmsProvider;
import org.oenexa.notification.repository.fake.InMemoryDlqRecordRepository;
import org.oenexa.notification.repository.fake.InMemoryEmailLogRepository;
import org.oenexa.notification.repository.fake.InMemoryNotificationRepository;
import org.oenexa.notification.repository.fake.InMemorySmsLogRepository;
import org.oenexa.notification.template.TemplateEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("NotificationServiceImpl Push & Query BDD Test Suite - Zero Mockito")
class NotificationPushAndQueryTest {

    private NotificationServiceImpl notificationService;

    @BeforeEach
    void setUp() {
        EmailServiceImpl emailService = new EmailServiceImpl(
                new PrimaryEmailProvider(), new FallbackEmailProvider(), new InMemoryEmailLogRepository());
        SmsServiceImpl smsService = new SmsServiceImpl(
                new PrimarySmsProvider(), new FallbackSmsProvider(), new InMemorySmsLogRepository());
        notificationService = new NotificationServiceImpl(
                new TemplateEngine(),
                emailService,
                smsService,
                new PushNotificationServiceImpl(),
                new InMemoryNotificationRepository(),
                new InMemoryDlqRecordRepository()
        );
    }

    @Test
    @DisplayName("Given valid Push notification, When sent, Then status is SENT with FCM_APNS")
    void testSendPushNotification_Success() {
        // Given
        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(300L)
                .channel(NotificationChannel.PUSH)
                .recipient("fcm-device-token")
                .subject("Push Title")
                .rawContent("Push Notification Body")
                .build();

        // When
        SendNotificationResponse response = notificationService.sendNotification(request);

        // Then
        assertNotNull(response);
        assertEquals(NotificationStatus.SENT, response.getStatus());
        assertEquals("FCM_APNS", response.getProviderUsed());
    }

    @Test
    @DisplayName("Given failing Push notification, When sent, Then route to DLQ")
    void testSendPushNotification_Failure() {
        // Given
        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(301L)
                .channel(NotificationChannel.PUSH)
                .recipient("fail_push_token")
                .subject("Push Title")
                .rawContent("Push Notification Body")
                .build();

        // When
        SendNotificationResponse response = notificationService.sendNotification(request);

        // Then
        assertNotNull(response);
        assertEquals(NotificationStatus.FAILED_DLQ, response.getStatus());
    }

    @Test
    @DisplayName("Given non-existent notification ID, When retrieved, Then throw IllegalArgumentException")
    void testGetNotificationById_NotFound() {
        // Given & When & Then
        assertThrows(IllegalArgumentException.class, () -> notificationService.getNotificationById(9999L));
    }

    @Test
    @DisplayName("Given user with notifications, When getNotificationsByUserId called, Then return list")
    void testGetNotificationsByUserId() {
        // Given
        SendNotificationRequest req1 = SendNotificationRequest.builder()
                .userId(777L)
                .channel(NotificationChannel.SMS)
                .recipient("+17770001111")
                .rawContent("Message 1")
                .build();
        SendNotificationRequest req2 = SendNotificationRequest.builder()
                .userId(777L)
                .channel(NotificationChannel.PUSH)
                .recipient("token-777")
                .rawContent("Message 2")
                .build();

        // When
        notificationService.sendNotification(req1);
        notificationService.sendNotification(req2);
        List<SendNotificationResponse> list = notificationService.getNotificationsByUserId(777L);

        // Then
        assertEquals(2, list.size());
    }
}
