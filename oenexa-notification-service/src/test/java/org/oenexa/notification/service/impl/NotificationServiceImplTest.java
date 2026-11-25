package org.oenexa.notification.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.notification.dto.*;
import org.oenexa.notification.entity.DlqRecordEntity;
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
import org.oenexa.notification.template.NotificationTemplate;
import org.oenexa.notification.template.TemplateEngine;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("NotificationServiceImpl Test Suite - Zero Mockito")
class NotificationServiceImplTest {

    private TemplateEngine templateEngine;
    private PrimaryEmailProvider primaryEmailProvider;
    private FallbackEmailProvider fallbackEmailProvider;
    private PrimarySmsProvider primarySmsProvider;
    private FallbackSmsProvider fallbackSmsProvider;

    private EmailServiceImpl emailService;
    private SmsServiceImpl smsService;
    private PushNotificationServiceImpl pushService;

    private InMemoryNotificationRepository notificationRepository;
    private InMemoryDlqRecordRepository dlqRecordRepository;
    private InMemoryEmailLogRepository emailLogRepository;
    private InMemorySmsLogRepository smsLogRepository;

    private NotificationServiceImpl notificationService;

    @BeforeEach
    void setUp() {
        templateEngine = new TemplateEngine();
        primaryEmailProvider = new PrimaryEmailProvider();
        fallbackEmailProvider = new FallbackEmailProvider();
        emailLogRepository = new InMemoryEmailLogRepository();
        emailService = new EmailServiceImpl(primaryEmailProvider, fallbackEmailProvider, emailLogRepository);

        primarySmsProvider = new PrimarySmsProvider();
        fallbackSmsProvider = new FallbackSmsProvider();
        smsLogRepository = new InMemorySmsLogRepository();
        smsService = new SmsServiceImpl(primarySmsProvider, fallbackSmsProvider, smsLogRepository);

        pushService = new PushNotificationServiceImpl();

        notificationRepository = new InMemoryNotificationRepository();
        dlqRecordRepository = new InMemoryDlqRecordRepository();

        notificationService = new NotificationServiceImpl(
                templateEngine,
                emailService,
                smsService,
                pushService,
                notificationRepository,
                dlqRecordRepository
        );
    }

    @Test
    @DisplayName("Given default constructors on notification, email, and sms services, When queried, Then handle uninjected dependencies safely")
    void testDefaultConstructor() {
        // Given
        NotificationServiceImpl defaultService = new NotificationServiceImpl();
        EmailServiceImpl defaultEmailService = new EmailServiceImpl();
        SmsServiceImpl defaultSmsService = new SmsServiceImpl();

        // When & Then
        assertNotNull(defaultService);
        assertNull(defaultService.getNotificationById(1L));
        assertTrue(defaultService.getNotificationsByUserId(1L).isEmpty());
        assertTrue(defaultService.getActiveDlqRecords().isEmpty());
        assertFalse(defaultService.reprocessDlq("DLQ-123"));
        assertFalse(defaultEmailService.sendEmail("a@b.com", "s", "b", 1L));
        assertNull(defaultEmailService.getLastUsedProvider());
        assertFalse(defaultSmsService.sendSms("+12345", "msg", 1L));
        assertNull(defaultSmsService.getLastUsedProvider());
    }

    @Test
    @DisplayName("Given invalid request parameters, When sendNotification called, Then throw IllegalArgumentException")
    void testSendNotificationValidation() {
        assertThrows(IllegalArgumentException.class, () -> notificationService.sendNotification(null));

        SendNotificationRequest nullChannel = SendNotificationRequest.builder()
                .recipient("user@oenexa.org")
                .build();
        assertThrows(IllegalArgumentException.class, () -> notificationService.sendNotification(nullChannel));

        SendNotificationRequest blankRecipient = SendNotificationRequest.builder()
                .channel(NotificationChannel.EMAIL)
                .recipient("   ")
                .build();
        assertThrows(IllegalArgumentException.class, () -> notificationService.sendNotification(blankRecipient));

        SendNotificationRequest nullRecipient = SendNotificationRequest.builder()
                .channel(NotificationChannel.EMAIL)
                .recipient(null)
                .build();
        assertThrows(IllegalArgumentException.class, () -> notificationService.sendNotification(nullRecipient));
    }

    @Test
    @DisplayName("Given email request with null template and null content/subject, When sent, Then use safe defaults")
    void testSendEmail_NullTemplateAndRawContent() {
        // Given
        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(150L)
                .channel(NotificationChannel.EMAIL)
                .recipient("default_case@oenexa.org")
                .build();

        // When
        SendNotificationResponse response = notificationService.sendNotification(request);

        // Then
        assertNotNull(response);
        assertEquals(NotificationStatus.SENT, response.getStatus());
        assertEquals("OENEXA Notification", response.getSubject());
        assertEquals("", response.getRenderedContent());
    }

    @Test
    @DisplayName("Given template request with custom explicit subject, When sent, Then preserve explicit subject")
    void testSendEmail_TemplateWithCustomSubject() {
        // Given
        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(151L)
                .channel(NotificationChannel.EMAIL)
                .recipient("custom_subj@oenexa.org")
                .subject("Custom Override Subject")
                .template(NotificationTemplate.OTP_VERIFICATION)
                .variables(Map.of("code", "112233", "ttlMinutes", 5))
                .build();

        // When
        SendNotificationResponse response = notificationService.sendNotification(request);

        // Then
        assertNotNull(response);
        assertEquals("Custom Override Subject", response.getSubject());
        assertTrue(response.getRenderedContent().contains("112233"));
    }

    @Test
    @DisplayName("Given email request with blank subject or rawContent-only combinations, When sent, Then resolve defaults safely")
    void testSendEmail_SubjectAndContentPermutations() {
        // Given
        SendNotificationRequest subjectOnly = SendNotificationRequest.builder()
                .userId(152L)
                .channel(NotificationChannel.EMAIL)
                .recipient("subj_only@oenexa.org")
                .subject("Subject Only")
                .build();
        SendNotificationRequest blankSubjRawBody = SendNotificationRequest.builder()
                .userId(153L)
                .channel(NotificationChannel.EMAIL)
                .recipient("raw_only@oenexa.org")
                .subject("   ")
                .rawContent("Raw body only")
                .build();
        SendNotificationRequest blankSubjTemplate = SendNotificationRequest.builder()
                .userId(154L)
                .channel(NotificationChannel.EMAIL)
                .recipient("tmpl_blank_subj@oenexa.org")
                .subject("  ")
                .template(NotificationTemplate.KYC_STATUS_UPDATE)
                .variables(Map.of("status", "VERIFIED", "tier", "TIER_2"))
                .build();

        // When
        SendNotificationResponse r1 = notificationService.sendNotification(subjectOnly);
        SendNotificationResponse r2 = notificationService.sendNotification(blankSubjRawBody);
        SendNotificationResponse r3 = notificationService.sendNotification(blankSubjTemplate);

        // Then
        assertEquals("Subject Only", r1.getSubject());
        assertEquals("", r1.getRenderedContent());
        assertEquals("OENEXA Notification", r2.getSubject());
        assertEquals("Raw body only", r2.getRenderedContent());
        assertEquals("KYC Compliance Status Update", r3.getSubject());
        assertTrue(r3.getRenderedContent().contains("VERIFIED"));
    }

    @Test
    @DisplayName("Given valid email notification with OTP template, When sent, Then status is SENT with AWS_SES")
    void testSendEmailNotification_PrimarySuccess() {
        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(100L)
                .channel(NotificationChannel.EMAIL)
                .recipient("trader@oenexa.org")
                .template(NotificationTemplate.OTP_VERIFICATION)
                .variables(Map.of("code", "991823", "ttlMinutes", 10))
                .build();

        SendNotificationResponse response = notificationService.sendNotification(request);

        assertNotNull(response);
        assertNotNull(response.getId());
        assertEquals(NotificationStatus.SENT, response.getStatus());
        assertEquals("AWS_SES", response.getProviderUsed());
        assertEquals("OENEXA Security Verification", response.getSubject());
        assertTrue(response.getRenderedContent().contains("991823"));
        assertEquals(0, response.getRetryCount());
        assertNull(response.getDlqReason());
    }

    @Test
    @DisplayName("Given primary email provider down, When sent, Then failover to SENDGRID_BACKUP and mark SENT")
    void testSendEmailNotification_FallbackSuccess() {
        primaryEmailProvider.setSimulateFailure(true);

        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(101L)
                .channel(NotificationChannel.EMAIL)
                .recipient("trader@oenexa.org")
                .template(NotificationTemplate.DEPOSIT_CONFIRMED)
                .variables(Map.of("amount", "5000", "currency", "USDT", "txHash", "0x987654"))
                .build();

        SendNotificationResponse response = notificationService.sendNotification(request);

        assertNotNull(response);
        assertEquals(NotificationStatus.SENT, response.getStatus());
        assertEquals("SENDGRID_BACKUP", response.getProviderUsed());
    }

    @Test
    @DisplayName("Given all email providers down, When sent, Then mark FAILED_DLQ and create DLQ record")
    void testSendEmailNotification_CompleteFailure_RoutesToDlq() {
        primaryEmailProvider.setSimulateFailure(true);
        fallbackEmailProvider.setSimulateFailure(true);

        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(102L)
                .channel(NotificationChannel.EMAIL)
                .recipient("trader@oenexa.org")
                .subject("Important Alert")
                .rawContent("Alert: critical maintenance")
                .build();

        SendNotificationResponse response = notificationService.sendNotification(request);

        assertNotNull(response);
        assertEquals(NotificationStatus.FAILED_DLQ, response.getStatus());
        assertEquals(1, response.getRetryCount());
        assertTrue(response.getDlqReason().contains("Exhausted all available providers"));

        List<DlqRecordDto> dlqRecords = notificationService.getActiveDlqRecords();
        assertEquals(1, dlqRecords.size());
        DlqRecordDto dlq = dlqRecords.get(0);
        assertEquals(response.getId(), dlq.getOriginalNotificationId());
        assertEquals(NotificationChannel.EMAIL, dlq.getChannel());
        assertEquals("trader@oenexa.org", dlq.getRecipient());
        assertFalse(dlq.getResolved());
    }

    @Test
    @DisplayName("Given valid SMS notification with ORDER_FILLED template, When sent, Then status is SENT with TWILIO_SMS")
    void testSendSmsNotification_PrimarySuccess() {
        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(200L)
                .channel(NotificationChannel.SMS)
                .recipient("+15559876543")
                .template(NotificationTemplate.ORDER_FILLED)
                .variables(Map.of("orderId", "ORD-111", "amount", "1.2", "asset", "ETH", "price", "3500"))
                .build();

        SendNotificationResponse response = notificationService.sendNotification(request);

        assertNotNull(response);
        assertEquals(NotificationStatus.SENT, response.getStatus());
        assertEquals("TWILIO_SMS", response.getProviderUsed());
        assertTrue(response.getRenderedContent().contains("ORD-111"));
    }

    @Test
    @DisplayName("Given primary SMS provider down, When sent, Then failover to INFOBIP_SMS")
    void testSendSmsNotification_FallbackSuccess() {
        primarySmsProvider.setSimulateFailure(true);

        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(201L)
                .channel(NotificationChannel.SMS)
                .recipient("+15559876543")
                .rawContent("Your withdrawal has been processed")
                .build();

        SendNotificationResponse response = notificationService.sendNotification(request);

        assertNotNull(response);
        assertEquals(NotificationStatus.SENT, response.getStatus());
        assertEquals("INFOBIP_SMS", response.getProviderUsed());
    }

    @Test
    @DisplayName("Given all SMS providers down, When sent, Then route to DLQ")
    void testSendSmsNotification_CompleteFailure() {
        primarySmsProvider.setSimulateFailure(true);
        fallbackSmsProvider.setSimulateFailure(true);

        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(202L)
                .channel(NotificationChannel.SMS)
                .recipient("+15559876543")
                .rawContent("Alert SMS")
                .build();

        SendNotificationResponse response = notificationService.sendNotification(request);

        assertNotNull(response);
        assertEquals(NotificationStatus.FAILED_DLQ, response.getStatus());

        List<DlqRecordDto> dlqRecords = notificationService.getActiveDlqRecords();
        assertEquals(1, dlqRecords.size());
        assertEquals(NotificationChannel.SMS, dlqRecords.get(0).getChannel());
    }
}
