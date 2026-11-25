package org.oenexa.notification.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.notification.dto.DlqRecordDto;
import org.oenexa.notification.dto.SendNotificationRequest;
import org.oenexa.notification.dto.SendNotificationResponse;
import org.oenexa.notification.dto.TemplateRenderRequest;
import org.oenexa.notification.dto.TemplateRenderResponse;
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

@DisplayName("NotificationServiceImpl Template & DLQ Test Suite - Zero Mockito")
class NotificationTemplateAndDlqTest {

    private PrimaryEmailProvider primaryEmailProvider;
    private FallbackEmailProvider fallbackEmailProvider;
    private PrimarySmsProvider primarySmsProvider;
    private FallbackSmsProvider fallbackSmsProvider;
    private InMemoryDlqRecordRepository dlqRecordRepository;
    private NotificationServiceImpl notificationService;

    @BeforeEach
    void setUp() {
        TemplateEngine templateEngine = new TemplateEngine();
        primaryEmailProvider = new PrimaryEmailProvider();
        fallbackEmailProvider = new FallbackEmailProvider();
        EmailServiceImpl emailService = new EmailServiceImpl(
                primaryEmailProvider, fallbackEmailProvider, new InMemoryEmailLogRepository());

        primarySmsProvider = new PrimarySmsProvider();
        fallbackSmsProvider = new FallbackSmsProvider();
        SmsServiceImpl smsService = new SmsServiceImpl(
                primarySmsProvider, fallbackSmsProvider, new InMemorySmsLogRepository());

        dlqRecordRepository = new InMemoryDlqRecordRepository();
        notificationService = new NotificationServiceImpl(
                templateEngine,
                emailService,
                smsService,
                new PushNotificationServiceImpl(),
                new InMemoryNotificationRepository(),
                dlqRecordRepository
        );
    }

    @Test
    @DisplayName("Given predefined template request, When renderTemplate called, Then return rendered body and subject")
    void testRenderTemplate_Predefined() {
        // Given
        TemplateRenderRequest request = TemplateRenderRequest.builder()
                .template(NotificationTemplate.WITHDRAWAL_CONFIRMED)
                .variables(Map.of("amount", "250", "currency", "SOL", "destination", "0xSolWallet"))
                .build();

        // When
        TemplateRenderResponse response = notificationService.renderTemplate(request);

        // Then
        assertNotNull(response);
        assertEquals("Withdrawal Processed", response.getSubject());
        assertTrue(response.getRenderedBody().contains("250 SOL"));
    }

    @Test
    @DisplayName("Given raw template request with variables, When renderTemplate called, Then substitute variables")
    void testRenderTemplate_Raw() {
        // Given
        TemplateRenderRequest request = TemplateRenderRequest.builder()
                .rawTemplate("Hello {{user}}, welcome!")
                .variables(Map.of("user", "David"))
                .build();

        // When
        TemplateRenderResponse response = notificationService.renderTemplate(request);

        // Then
        assertNotNull(response);
        assertEquals("Custom Notification", response.getSubject());
        assertEquals("Hello David, welcome!", response.getRenderedBody());
    }

    @Test
    @DisplayName("Given null or empty template render requests, When renderTemplate called, Then handle gracefully")
    void testRenderTemplate_NullValues() {
        // Given
        TemplateRenderRequest emptyRequest = TemplateRenderRequest.builder().build();

        // When & Then
        assertThrows(IllegalArgumentException.class, () -> notificationService.renderTemplate(null));
        TemplateRenderResponse response = notificationService.renderTemplate(emptyRequest);
        assertEquals("Notification", response.getSubject());
        assertEquals("", response.getRenderedBody());

        // Template without variables & raw blank template permutations
        TemplateRenderResponse tmplNoVars = notificationService.renderTemplate(
                TemplateRenderRequest.builder().template(NotificationTemplate.SECURITY_ALERT).build());
        assertEquals("OENEXA Security Warning", tmplNoVars.getSubject());

        TemplateRenderResponse rawNoVars = notificationService.renderTemplate(
                TemplateRenderRequest.builder().rawTemplate("Static body").build());
        assertEquals("Custom Notification", rawNoVars.getSubject());
        assertEquals("Static body", rawNoVars.getRenderedBody());

        TemplateRenderResponse rawBlank = notificationService.renderTemplate(
                TemplateRenderRequest.builder().rawTemplate("   ").build());
        assertEquals("Custom Notification", rawBlank.getSubject());
        assertEquals("   ", rawBlank.getRenderedBody());
    }

    @Test
    @DisplayName("Given email DLQ record, When reprocessed after provider recovery, Then mark resolved and update notification")
    void testReprocessDlq_Success() {
        // Given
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
        String dlqId = notificationService.getActiveDlqRecords().get(0).getDlqId();

        // When
        fallbackEmailProvider.setSimulateFailure(false);
        boolean reprocessResult = notificationService.reprocessDlq(dlqId);

        // Then
        assertTrue(reprocessResult);
        assertTrue(notificationService.getActiveDlqRecords().isEmpty());
        SendNotificationResponse original = notificationService.getNotificationById(initial.getId());
        assertEquals(NotificationStatus.SENT, original.getStatus());
        assertNull(original.getDlqReason());
        assertTrue(notificationService.reprocessDlq(dlqId));
    }

    @Test
    @DisplayName("Given SMS DLQ record, When reprocessed after SMS provider recovery, Then mark resolved")
    void testReprocessDlq_Sms_Success() {
        // Given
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

        // When
        fallbackSmsProvider.setSimulateFailure(false);
        boolean result = notificationService.reprocessDlq(dlqId);

        // Then
        assertTrue(result);
    }

    @Test
    @DisplayName("Given PUSH DLQ record, When reprocessed after push target corrected, Then mark resolved")
    void testReprocessDlq_Push_Success() {
        // Given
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

        // When
        boolean result = notificationService.reprocessDlq(dlq.getDlqId());

        // Then
        assertTrue(result);
    }

    @Test
    @DisplayName("Given DLQ record, When reprocessed while providers still fail, Then return false and keep unresolved")
    void testReprocessDlq_StillFailing() {
        // Given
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

        // When
        boolean reprocessResult = notificationService.reprocessDlq(dlqId);

        // Then
        assertFalse(reprocessResult);
        List<DlqRecordDto> active = notificationService.getActiveDlqRecords();
        assertEquals(1, active.size());
    }

    @Test
    @DisplayName("Given PUSH DLQ record still failing, When reprocessed, Then return false")
    void testReprocessDlq_Push_StillFailing() {
        // Given
        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(504L)
                .channel(NotificationChannel.PUSH)
                .recipient("fail_push_permanent")
                .build();
        notificationService.sendNotification(request);
        String dlqId = notificationService.getActiveDlqRecords().getFirst().getDlqId();

        // When
        boolean result = notificationService.reprocessDlq(dlqId);

        // Then
        assertFalse(result);
    }

    @Test
    @DisplayName("Given DLQ record with missing original notification, When reprocessed successfully, Then still mark DLQ resolved")
    void testReprocessDlq_OrphanRecord() {
        // Given
        DlqRecordEntity orphan = dlqRecordRepository.save(DlqRecordEntity.builder()
                .dlqId("DLQ-ORPHAN-1")
                .originalNotificationId(999999L)
                .channel(NotificationChannel.EMAIL)
                .recipient("orphan@oenexa.org")
                .payload("Orphan notification payload")
                .retryCount(0)
                .failureReason("Transient error")
                .resolved(false)
                .build());

        // When
        boolean result = notificationService.reprocessDlq(orphan.getDlqId());

        // Then
        assertTrue(result);
        assertTrue(notificationService.getActiveDlqRecords().isEmpty());
    }

    @Test
    @DisplayName("Given email and SMS services with null or throwing repository, When sending, Then handle gracefully")
    void testEmailAndSmsEdgeCases() {
        // Given
        EmailServiceImpl noRepoEmail = new EmailServiceImpl(primaryEmailProvider, fallbackEmailProvider, null);
        SmsServiceImpl noRepoSms = new SmsServiceImpl(primarySmsProvider, fallbackSmsProvider, null);
        InMemoryEmailLogRepository throwingEmailRepo = new InMemoryEmailLogRepository() {
            @Override
            @SuppressWarnings("unchecked")
            public org.oenexa.notification.entity.EmailLogEntity save(org.oenexa.notification.entity.EmailLogEntity entity) {
                throw new IllegalStateException("Simulated log write failure");
            }
        };
        InMemorySmsLogRepository throwingSmsRepo = new InMemorySmsLogRepository() {
            @Override
            @SuppressWarnings("unchecked")
            public org.oenexa.notification.entity.SmsLogEntity save(org.oenexa.notification.entity.SmsLogEntity entity) {
                throw new IllegalStateException("Simulated SMS log write failure");
            }
        };
        EmailServiceImpl throwingRepoEmail = new EmailServiceImpl(primaryEmailProvider, fallbackEmailProvider, throwingEmailRepo);
        SmsServiceImpl throwingRepoSms = new SmsServiceImpl(primarySmsProvider, fallbackSmsProvider, throwingSmsRepo);

        // When & Then
        assertTrue(noRepoEmail.sendEmail("ok@oenexa.org", "Sub", "Body", 1L));
        assertTrue(noRepoSms.sendSms("+15551112222", "Body", 1L));
        assertTrue(throwingRepoEmail.sendEmail("ok@oenexa.org", "Sub", "Body", 2L));
        assertTrue(throwingRepoSms.sendSms("+15551112222", "Body", 2L));

        // Providers missing + non-null repo logs UNKNOWN provider cleanly; null TemplateEngine falls back cleanly
        EmailServiceImpl noProvidersEmail = new EmailServiceImpl(null, null, new InMemoryEmailLogRepository());
        SmsServiceImpl noProvidersSms = new SmsServiceImpl(null, null, new InMemorySmsLogRepository());
        assertFalse(noProvidersEmail.sendEmail("x@oenexa.org", "Sub", "Body", 10L));
        assertFalse(noProvidersSms.sendSms("+15550009999", "Body", 11L));

        NotificationServiceImpl noEngineService = new NotificationServiceImpl(
                null,
                new EmailServiceImpl(primaryEmailProvider, fallbackEmailProvider, new InMemoryEmailLogRepository()),
                new SmsServiceImpl(primarySmsProvider, fallbackSmsProvider, new InMemorySmsLogRepository()),
                new PushNotificationServiceImpl(),
                new InMemoryNotificationRepository(),
                new InMemoryDlqRecordRepository()
        );
        SendNotificationResponse rTmpl = noEngineService.sendNotification(SendNotificationRequest.builder()
                .userId(901L)
                .channel(NotificationChannel.EMAIL)
                .recipient("noengine@oenexa.org")
                .template(NotificationTemplate.OTP_VERIFICATION)
                .build());
        assertNotNull(rTmpl.getRenderedContent());
        SendNotificationResponse rRaw = noEngineService.sendNotification(SendNotificationRequest.builder()
                .userId(902L)
                .channel(NotificationChannel.EMAIL)
                .recipient("noengine2@oenexa.org")
                .rawContent("Raw without engine")
                .build());
        assertEquals("Raw without engine", rRaw.getRenderedContent());

        TemplateRenderResponse renderedTmpl = noEngineService.renderTemplate(TemplateRenderRequest.builder()
                .template(NotificationTemplate.OTP_VERIFICATION)
                .build());
        assertNotNull(renderedTmpl.getRenderedBody());
        TemplateRenderResponse renderedRaw = noEngineService.renderTemplate(TemplateRenderRequest.builder()
                .rawTemplate("Plain body")
                .build());
        assertEquals("Plain body", renderedRaw.getRenderedBody());
    }

    @Test
    @DisplayName("Given unknown DLQ id, When reprocessed, Then throw IllegalArgumentException")
    void testReprocessDlq_NotFound() {
        // Given & When & Then
        assertThrows(IllegalArgumentException.class, () -> notificationService.reprocessDlq("DLQ-NONEXISTENT"));
    }

    @Test
    @DisplayName("Given providers and push service with null recipient inputs, When invoked, Then handle safely without NPE")
    void testProvidersWithNullInputs() {
        // Given & When & Then
        assertTrue(primaryEmailProvider.sendEmail(null, "sub", "body"));
        assertTrue(fallbackEmailProvider.sendEmail(null, "sub", "body"));
        assertTrue(primarySmsProvider.sendSms(null, "msg"));
        assertTrue(fallbackSmsProvider.sendSms(null, "msg"));
        PushNotificationServiceImpl push = new PushNotificationServiceImpl();
        assertTrue(push.sendPush(null, null, "msg", 1L));
        assertEquals("FCM_APNS", push.getLastUsedProvider());
    }
}
