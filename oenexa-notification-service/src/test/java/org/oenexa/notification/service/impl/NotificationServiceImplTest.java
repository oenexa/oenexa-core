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
    @DisplayName("Given default constructor, When instantiated, Then object is not null")
    void testDefaultConstructor() {
        NotificationServiceImpl defaultService = new NotificationServiceImpl();
        assertNotNull(defaultService);
        assertNull(defaultService.getNotificationById(1L));
        assertTrue(defaultService.getNotificationsByUserId(1L).isEmpty());
        assertTrue(defaultService.getActiveDlqRecords().isEmpty());
        assertFalse(defaultService.reprocessDlq("DLQ-123"));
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

    @Test
    @DisplayName("Given valid Push notification, When sent, Then status is SENT with FCM_APNS")
    void testSendPushNotification_Success() {
        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(300L)
                .channel(NotificationChannel.PUSH)
                .recipient("fcm-device-token")
                .subject("Push Title")
                .rawContent("Push Notification Body")
                .build();

        SendNotificationResponse response = notificationService.sendNotification(request);

        assertNotNull(response);
        assertEquals(NotificationStatus.SENT, response.getStatus());
        assertEquals("FCM_APNS", response.getProviderUsed());
    }

    @Test
    @DisplayName("Given failing Push notification, When sent, Then route to DLQ")
    void testSendPushNotification_Failure() {
        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(301L)
                .channel(NotificationChannel.PUSH)
                .recipient("fail_push_token")
                .subject("Push Title")
                .rawContent("Push Notification Body")
                .build();

        SendNotificationResponse response = notificationService.sendNotification(request);

        assertNotNull(response);
        assertEquals(NotificationStatus.FAILED_DLQ, response.getStatus());
    }

    @Test
    @DisplayName("Given renderTemplate request, When template provided, Then return rendered body and subject")
    void testRenderTemplate_Predefined() {
        TemplateRenderRequest request = TemplateRenderRequest.builder()
                .template(NotificationTemplate.WITHDRAWAL_CONFIRMED)
                .variables(Map.of("amount", "250", "currency", "SOL", "destination", "0xSolWallet"))
                .build();

        TemplateRenderResponse response = notificationService.renderTemplate(request);

        assertNotNull(response);
        assertEquals("Withdrawal Processed", response.getSubject());
        assertTrue(response.getRenderedBody().contains("250 SOL"));
    }

    @Test
    @DisplayName("Given renderTemplate request with rawTemplate, When rendered, Then substitute vars")
    void testRenderTemplate_Raw() {
        TemplateRenderRequest request = TemplateRenderRequest.builder()
                .rawTemplate("Hello {{user}}, welcome!")
                .variables(Map.of("user", "David"))
                .build();

        TemplateRenderResponse response = notificationService.renderTemplate(request);

        assertNotNull(response);
        assertEquals("Custom Notification", response.getSubject());
        assertEquals("Hello David, welcome!", response.getRenderedBody());
    }

    @Test
    @DisplayName("Given renderTemplate request with null values, When rendered, Then handle gracefully")
    void testRenderTemplate_NullValues() {
        assertThrows(IllegalArgumentException.class, () -> notificationService.renderTemplate(null));

        TemplateRenderRequest emptyRequest = TemplateRenderRequest.builder().build();
        TemplateRenderResponse response = notificationService.renderTemplate(emptyRequest);
        assertEquals("Notification", response.getSubject());
        assertEquals("", response.getRenderedBody());
    }

    @Test
    @DisplayName("Given DLQ record, When reprocessed and provider recovers, Then mark resolved and update original notification")
    void testReprocessDlq_Success() {
        // First fail both providers to produce a DLQ record
        primaryEmailProvider.setSimulateFailure(true);
        fallbackEmailProvider.setSimulateFailure(true);

        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(500L)
                .channel(NotificationChannel.EMAIL)
                .recipient("reprocess@oenexa.org")
                .rawContent("Reprocess Test")
                .build();

        SendNotificationResponse initial = notificationService.sendNotification(request);
        assertEquals(NotificationStatus.FAILED_DLQ, initial.getStatus());

        List<DlqRecordDto> dlqRecords = notificationService.getActiveDlqRecords();
        assertEquals(1, dlqRecords.size());
        String dlqId = dlqRecords.get(0).getDlqId();

        // Now restore fallback provider and reprocess
        fallbackEmailProvider.setSimulateFailure(false);
        boolean reprocessResult = notificationService.reprocessDlq(dlqId);

        assertTrue(reprocessResult);
        assertTrue(notificationService.getActiveDlqRecords().isEmpty());

        SendNotificationResponse original = notificationService.getNotificationById(initial.getId());
        assertEquals(NotificationStatus.SENT, original.getStatus());
        assertNull(original.getDlqReason());

        // Calling reprocess again when already resolved returns true
        assertTrue(notificationService.reprocessDlq(dlqId));
    }

    @Test
    @DisplayName("Given SMS DLQ record, When reprocessed and SMS succeeds, Then mark resolved")
    void testReprocessDlq_Sms_Success() {
        primarySmsProvider.setSimulateFailure(true);
        fallbackSmsProvider.setSimulateFailure(true);

        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(502L)
                .channel(NotificationChannel.SMS)
                .recipient("+15550001122")
                .rawContent("SMS DLQ")
                .build();
        notificationService.sendNotification(request);

        String dlqId = notificationService.getActiveDlqRecords().get(0).getDlqId();
        fallbackSmsProvider.setSimulateFailure(false);

        boolean result = notificationService.reprocessDlq(dlqId);
        assertTrue(result);
    }

    @Test
    @DisplayName("Given PUSH DLQ record, When reprocessed and Push succeeds, Then mark resolved")
    void testReprocessDlq_Push_Success() {
        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(503L)
                .channel(NotificationChannel.PUSH)
                .recipient("fail_push_then_succeed")
                .rawContent("Push DLQ")
                .build();
        notificationService.sendNotification(request);

        DlqRecordEntity dlq = dlqRecordRepository.findAll().get(0);
        dlq.setRecipient("valid_push_token");
        dlqRecordRepository.save(dlq);

        boolean result = notificationService.reprocessDlq(dlq.getDlqId());
        assertTrue(result);
    }

    @Test
    @DisplayName("Given DLQ record, When reprocessed and provider still failing, Then return false and keep unresolved")
    void testReprocessDlq_StillFailing() {
        primaryEmailProvider.setSimulateFailure(true);
        fallbackEmailProvider.setSimulateFailure(true);

        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(501L)
                .channel(NotificationChannel.EMAIL)
                .recipient("reprocess_fail@oenexa.org")
                .rawContent("Reprocess Fail Test")
                .build();

        notificationService.sendNotification(request);
        String dlqId = notificationService.getActiveDlqRecords().get(0).getDlqId();

        boolean reprocessResult = notificationService.reprocessDlq(dlqId);
        assertFalse(reprocessResult);
        assertEquals(1, notificationService.getActiveDlqRecords().size());
    }

    @Test
    @DisplayName("Given unknown DLQ id, When reprocessed, Then throw IllegalArgumentException")
    void testReprocessDlq_NotFound() {
        assertThrows(IllegalArgumentException.class, () -> notificationService.reprocessDlq("DLQ-NONEXISTENT"));
    }

    @Test
    @DisplayName("Given non-existent notification ID, When retrieved, Then throw IllegalArgumentException")
    void testGetNotificationById_NotFound() {
        assertThrows(IllegalArgumentException.class, () -> notificationService.getNotificationById(9999L));
    }

    @Test
    @DisplayName("Given user with notifications, When getNotificationsByUserId called, Then return list")
    void testGetNotificationsByUserId() {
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

        notificationService.sendNotification(req1);
        notificationService.sendNotification(req2);

        List<SendNotificationResponse> list = notificationService.getNotificationsByUserId(777L);
        assertEquals(2, list.size());
    }
}
