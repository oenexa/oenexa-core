package org.oenexa.notification.kafka.consumer;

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
import org.oenexa.notification.service.NotificationService;
import org.oenexa.notification.service.impl.EmailServiceImpl;
import org.oenexa.notification.service.impl.NotificationServiceImpl;
import org.oenexa.notification.service.impl.PushNotificationServiceImpl;
import org.oenexa.notification.service.impl.SmsServiceImpl;
import org.oenexa.notification.template.TemplateEngine;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("NotificationEventConsumer Test Suite - Zero Mockito")
class NotificationEventConsumerTest {

    private NotificationEventConsumer consumer;
    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        TemplateEngine templateEngine = new TemplateEngine();
        PrimaryEmailProvider primaryEmail = new PrimaryEmailProvider();
        FallbackEmailProvider fallbackEmail = new FallbackEmailProvider();
        InMemoryEmailLogRepository emailLogRepo = new InMemoryEmailLogRepository();
        EmailServiceImpl emailService = new EmailServiceImpl(primaryEmail, fallbackEmail, emailLogRepo);

        PrimarySmsProvider primarySms = new PrimarySmsProvider();
        FallbackSmsProvider fallbackSms = new FallbackSmsProvider();
        InMemorySmsLogRepository smsLogRepo = new InMemorySmsLogRepository();
        SmsServiceImpl smsService = new SmsServiceImpl(primarySms, fallbackSms, smsLogRepo);

        PushNotificationServiceImpl pushService = new PushNotificationServiceImpl();
        InMemoryNotificationRepository notifRepo = new InMemoryNotificationRepository();
        InMemoryDlqRecordRepository dlqRepo = new InMemoryDlqRecordRepository();

        notificationService = new NotificationServiceImpl(
                templateEngine,
                emailService,
                smsService,
                pushService,
                notifRepo,
                dlqRepo
        );

        consumer = new NotificationEventConsumer(notificationService);
    }

    @Test
    @DisplayName("Given valid Kafka event, When consumer triggered, Then dispatch notification and return response")
    void testConsumeNotificationEvent_Success() {
        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(10L)
                .channel(NotificationChannel.EMAIL)
                .recipient("kafka_event@oenexa.org")
                .subject("Kafka Event Notification")
                .rawContent("Kafka payload content")
                .build();

        SendNotificationResponse response = consumer.consumeNotificationEvent(request);

        assertNotNull(response);
        assertEquals(NotificationStatus.SENT, response.getStatus());
        assertEquals("AWS_SES", response.getProviderUsed());
    }

    @Test
    @DisplayName("Given null event, When consumer triggered, Then return null gracefully")
    void testConsumeNotificationEvent_NullRequest() {
        SendNotificationResponse response = consumer.consumeNotificationEvent(null);
        assertNull(response);
    }

    @Test
    @DisplayName("Given default constructor with null service, When consumer triggered, Then return null gracefully")
    void testConsumeNotificationEvent_NullService() {
        NotificationEventConsumer defaultConsumer = new NotificationEventConsumer();
        SendNotificationRequest request = SendNotificationRequest.builder()
                .recipient("test@oenexa.org")
                .build();

        SendNotificationResponse response = defaultConsumer.consumeNotificationEvent(request);
        assertNull(response);
    }

    @Test
    @DisplayName("Given invalid request that causes service exception, When consumer triggered, Then catch and return null")
    void testConsumeNotificationEvent_ExceptionHandling() {
        SendNotificationRequest invalidRequest = SendNotificationRequest.builder()
                .recipient("test@oenexa.org")
                .channel(null) // Causes IllegalArgumentException
                .build();

        SendNotificationResponse response = consumer.consumeNotificationEvent(invalidRequest);
        assertNull(response);
    }
}
