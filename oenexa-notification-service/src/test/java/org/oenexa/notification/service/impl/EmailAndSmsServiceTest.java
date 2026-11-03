package org.oenexa.notification.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.notification.entity.EmailLogEntity;
import org.oenexa.notification.entity.SmsLogEntity;
import org.oenexa.notification.provider.*;
import org.oenexa.notification.repository.fake.InMemoryEmailLogRepository;
import org.oenexa.notification.repository.fake.InMemorySmsLogRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Email, SMS & Push Services Test Suite - Zero Mockito")
class EmailAndSmsServiceTest {

    private PrimaryEmailProvider primaryEmailProvider;
    private FallbackEmailProvider fallbackEmailProvider;
    private InMemoryEmailLogRepository emailLogRepository;
    private EmailServiceImpl emailService;

    private PrimarySmsProvider primarySmsProvider;
    private FallbackSmsProvider fallbackSmsProvider;
    private InMemorySmsLogRepository smsLogRepository;
    private SmsServiceImpl smsService;

    private PushNotificationServiceImpl pushService;

    @BeforeEach
    void setUp() {
        primaryEmailProvider = new PrimaryEmailProvider();
        fallbackEmailProvider = new FallbackEmailProvider();
        emailLogRepository = new InMemoryEmailLogRepository();
        emailService = new EmailServiceImpl(primaryEmailProvider, fallbackEmailProvider, emailLogRepository);

        primarySmsProvider = new PrimarySmsProvider();
        fallbackSmsProvider = new FallbackSmsProvider();
        smsLogRepository = new InMemorySmsLogRepository();
        smsService = new SmsServiceImpl(primarySmsProvider, fallbackSmsProvider, smsLogRepository);

        pushService = new PushNotificationServiceImpl();
    }

    @Test
    @DisplayName("Given EmailServiceImpl default constructor, When instantiated, Then object is not null")
    void testEmailServiceDefaultConstructor() {
        EmailServiceImpl defaultService = new EmailServiceImpl();
        assertNotNull(defaultService);
        assertFalse(defaultService.sendEmail("test@oenexa.org", "Subj", "Body", 1L));
    }

    @Test
    @DisplayName("Given primary email provider healthy, When sendEmail called, Then AWS_SES is used and SENT logged")
    void testEmailService_PrimarySuccess() {
        boolean sent = emailService.sendEmail("user@oenexa.org", "Welcome", "Welcome to OENEXA", 101L);

        assertTrue(sent);
        assertEquals("AWS_SES", emailService.getLastUsedProvider());

        List<EmailLogEntity> logs = emailLogRepository.findByRecipientEmail("user@oenexa.org");
        assertEquals(1, logs.size());
        assertEquals("AWS_SES", logs.get(0).getProvider());
        assertEquals("SENT", logs.get(0).getStatus());
        assertEquals(101L, logs.get(0).getNotificationId());
    }

    @Test
    @DisplayName("Given primary email provider failure, When sendEmail called, Then fallback to SENDGRID_BACKUP and succeed")
    void testEmailService_FallbackSuccess() {
        primaryEmailProvider.setSimulateFailure(true);

        boolean sent = emailService.sendEmail("user@oenexa.org", "Welcome", "Welcome to OENEXA", 102L);

        assertTrue(sent);
        assertEquals("SENDGRID_BACKUP", emailService.getLastUsedProvider());

        List<EmailLogEntity> logs = emailLogRepository.findByNotificationId(102L);
        assertEquals(1, logs.size());
        assertEquals("SENDGRID_BACKUP", logs.get(0).getProvider());
        assertEquals("SENT", logs.get(0).getStatus());
    }

    @Test
    @DisplayName("Given both email providers failure, When sendEmail called, Then return false and log FAILED")
    void testEmailService_AllFailed() {
        primaryEmailProvider.setSimulateFailure(true);
        fallbackEmailProvider.setSimulateFailure(true);

        boolean sent = emailService.sendEmail("user@oenexa.org", "Welcome", "Welcome to OENEXA", 103L);

        assertFalse(sent);
        assertEquals("SENDGRID_BACKUP", emailService.getLastUsedProvider());

        List<EmailLogEntity> logs = emailLogRepository.findByNotificationId(103L);
        assertEquals(1, logs.size());
        assertEquals("FAILED", logs.get(0).getStatus());
    }

    @Test
    @DisplayName("Given providers throwing exceptions, When sendEmail called, Then catch gracefully and return false")
    void testEmailService_ExceptionsHandling() {
        EmailProvider throwingPrimary = new EmailProvider() {
            @Override public String getProviderName() { return "THROWING_PRIMARY"; }
            @Override public boolean sendEmail(String recipient, String subject, String content) {
                throw new RuntimeException("Primary connection timeout");
            }
        };
        EmailProvider throwingFallback = new EmailProvider() {
            @Override public String getProviderName() { return "THROWING_FALLBACK"; }
            @Override public boolean sendEmail(String recipient, String subject, String content) {
                throw new RuntimeException("Fallback connection timeout");
            }
        };
        InMemoryEmailLogRepository throwingRepo = new InMemoryEmailLogRepository() {
            @Override public <S extends EmailLogEntity> S save(S entity) {
                throw new RuntimeException("DB down");
            }
        };

        EmailServiceImpl service = new EmailServiceImpl(throwingPrimary, throwingFallback, throwingRepo);
        boolean result = service.sendEmail("test@oenexa.org", "Subj", "Body", 104L);
        assertFalse(result);
    }

    @Test
    @DisplayName("Given SmsServiceImpl default constructor, When instantiated, Then object is not null")
    void testSmsServiceDefaultConstructor() {
        SmsServiceImpl defaultService = new SmsServiceImpl();
        assertNotNull(defaultService);
        assertFalse(defaultService.sendSms("+1234567890", "Body", 1L));
    }

    @Test
    @DisplayName("Given primary SMS provider healthy, When sendSms called, Then TWILIO_SMS is used and SENT logged")
    void testSmsService_PrimarySuccess() {
        boolean sent = smsService.sendSms("+15551234567", "Your verification code is 1234", 201L);

        assertTrue(sent);
        assertEquals("TWILIO_SMS", smsService.getLastUsedProvider());

        List<SmsLogEntity> logs = smsLogRepository.findByPhoneNumber("+15551234567");
        assertEquals(1, logs.size());
        assertEquals("TWILIO_SMS", logs.get(0).getProvider());
        assertEquals("SENT", logs.get(0).getStatus());
        assertEquals(201L, logs.get(0).getNotificationId());
    }

    @Test
    @DisplayName("Given primary SMS provider failure, When sendSms called, Then fallback to INFOBIP_SMS and succeed")
    void testSmsService_FallbackSuccess() {
        primarySmsProvider.setSimulateFailure(true);

        boolean sent = smsService.sendSms("+15551234567", "Your verification code is 1234", 202L);

        assertTrue(sent);
        assertEquals("INFOBIP_SMS", smsService.getLastUsedProvider());

        List<SmsLogEntity> logs = smsLogRepository.findByNotificationId(202L);
        assertEquals(1, logs.size());
        assertEquals("INFOBIP_SMS", logs.get(0).getProvider());
        assertEquals("SENT", logs.get(0).getStatus());
    }

    @Test
    @DisplayName("Given both SMS providers failure, When sendSms called, Then return false and log FAILED")
    void testSmsService_AllFailed() {
        primarySmsProvider.setSimulateFailure(true);
        fallbackSmsProvider.setSimulateFailure(true);

        boolean sent = smsService.sendSms("+15551234567", "Your verification code is 1234", 203L);

        assertFalse(sent);
        assertEquals("INFOBIP_SMS", smsService.getLastUsedProvider());

        List<SmsLogEntity> logs = smsLogRepository.findByNotificationId(203L);
        assertEquals(1, logs.size());
        assertEquals("FAILED", logs.get(0).getStatus());
    }

    @Test
    @DisplayName("Given SMS providers throwing exceptions, When sendSms called, Then catch gracefully and return false")
    void testSmsService_ExceptionsHandling() {
        SmsProvider throwingPrimary = new SmsProvider() {
            @Override public String getProviderName() { return "THROWING_PRIMARY"; }
            @Override public boolean sendSms(String phoneNumber, String message) {
                throw new RuntimeException("Primary SMS timeout");
            }
        };
        SmsProvider throwingFallback = new SmsProvider() {
            @Override public String getProviderName() { return "THROWING_FALLBACK"; }
            @Override public boolean sendSms(String phoneNumber, String message) {
                throw new RuntimeException("Fallback SMS timeout");
            }
        };
        InMemorySmsLogRepository throwingRepo = new InMemorySmsLogRepository() {
            @Override public <S extends SmsLogEntity> S save(S entity) {
                throw new RuntimeException("DB down");
            }
        };

        SmsServiceImpl service = new SmsServiceImpl(throwingPrimary, throwingFallback, throwingRepo);
        boolean result = service.sendSms("+1234567890", "Test", 204L);
        assertFalse(result);
    }

    @Test
    @DisplayName("Given PushNotificationServiceImpl, When valid push sent, Then succeed with FCM_APNS")
    void testPushService_Success() {
        boolean sent = pushService.sendPush("device-token-123", "Title", "Body", 301L);
        assertTrue(sent);
        assertEquals("FCM_APNS", pushService.getLastUsedProvider());
    }

    @Test
    @DisplayName("Given PushNotificationServiceImpl with fail_push recipient, When sending, Then return false")
    void testPushService_Failure() {
        boolean sent = pushService.sendPush("fail_push_token", "Title", "Body", 302L);
        assertFalse(sent);
    }
}
