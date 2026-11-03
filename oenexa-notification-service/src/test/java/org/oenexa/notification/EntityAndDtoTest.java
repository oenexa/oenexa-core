package org.oenexa.notification;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.notification.config.EmailConfig;
import org.oenexa.notification.config.SmsConfig;
import org.oenexa.notification.dto.*;
import org.oenexa.notification.entity.*;
import org.oenexa.notification.template.NotificationTemplate;

import java.time.LocalDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Notification Entity, DTO & Config Test Suite - Zero Mockito")
class EntityAndDtoTest {

    @Test
    @DisplayName("Test NotificationEntity properties and AuditableEntity behavior")
    void testNotificationEntity() {
        NotificationEntity entity = new NotificationEntity();
        entity.setId(1L);
        entity.setUuid("uuid-123");
        entity.setUserId(2L);
        entity.setChannel(NotificationChannel.EMAIL);
        entity.setRecipient("user@oenexa.org");
        entity.setSubject("Alert");
        entity.setRenderedContent("Body text");
        entity.setStatus(NotificationStatus.PENDING);
        entity.setProviderUsed("AWS_SES");
        entity.setRetryCount(2);
        entity.setDlqReason("Timeout");
        entity.setCreatedBy("admin");
        entity.setUpdatedBy("system");
        entity.setVersion(1L);
        entity.setCreatedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());

        assertEquals(1L, entity.getId());
        assertEquals("uuid-123", entity.getUuid());
        assertEquals(2L, entity.getUserId());
        assertEquals(NotificationChannel.EMAIL, entity.getChannel());
        assertEquals("user@oenexa.org", entity.getRecipient());
        assertEquals("Alert", entity.getSubject());
        assertEquals("Body text", entity.getRenderedContent());
        assertEquals(NotificationStatus.PENDING, entity.getStatus());
        assertEquals("AWS_SES", entity.getProviderUsed());
        assertEquals(2, entity.getRetryCount());
        assertEquals("Timeout", entity.getDlqReason());
        assertEquals("admin", entity.getCreatedBy());
        assertEquals("system", entity.getUpdatedBy());
        assertEquals(1L, entity.getVersion());
        assertNotNull(entity.getCreatedAt());
        assertNotNull(entity.getUpdatedAt());

        // Soft delete & restore
        assertFalse(entity.isDeleted());
        entity.softDelete("auditor");
        assertTrue(entity.isDeleted());
        assertEquals("auditor", entity.getDeletedBy());
        assertNotNull(entity.getDeletedAt());

        entity.restore();
        assertFalse(entity.isDeleted());
        assertNull(entity.getDeletedAt());
        assertNull(entity.getDeletedBy());

        // Builder check
        NotificationEntity built = NotificationEntity.builder()
                .userId(3L)
                .channel(NotificationChannel.SMS)
                .recipient("+1234567890")
                .status(NotificationStatus.SENT)
                .build();
        assertNotNull(built);
        assertEquals(NotificationChannel.SMS, built.getChannel());
    }

    @Test
    @DisplayName("Test EmailLogEntity properties")
    void testEmailLogEntity() {
        EmailLogEntity log = new EmailLogEntity();
        log.setId(10L);
        log.setNotificationId(1L);
        log.setRecipientEmail("mail@oenexa.org");
        log.setSubject("Test");
        log.setProvider("AWS_SES");
        log.setStatus("SENT");

        assertEquals(10L, log.getId());
        assertEquals(1L, log.getNotificationId());
        assertEquals("mail@oenexa.org", log.getRecipientEmail());
        assertEquals("Test", log.getSubject());
        assertEquals("AWS_SES", log.getProvider());
        assertEquals("SENT", log.getStatus());

        EmailLogEntity built = EmailLogEntity.builder()
                .recipientEmail("build@oenexa.org")
                .status("FAILED")
                .build();
        assertNotNull(built);
    }

    @Test
    @DisplayName("Test SmsLogEntity properties")
    void testSmsLogEntity() {
        SmsLogEntity log = new SmsLogEntity();
        log.setId(20L);
        log.setNotificationId(2L);
        log.setPhoneNumber("+123456");
        log.setProvider("TWILIO_SMS");
        log.setStatus("SENT");

        assertEquals(20L, log.getId());
        assertEquals(2L, log.getNotificationId());
        assertEquals("+123456", log.getPhoneNumber());
        assertEquals("TWILIO_SMS", log.getProvider());
        assertEquals("SENT", log.getStatus());

        SmsLogEntity built = SmsLogEntity.builder()
                .phoneNumber("+999999")
                .status("RETRYING")
                .build();
        assertNotNull(built);
    }

    @Test
    @DisplayName("Test DlqRecordEntity properties")
    void testDlqRecordEntity() {
        DlqRecordEntity dlq = new DlqRecordEntity();
        dlq.setId(30L);
        dlq.setDlqId("DLQ-TEST");
        dlq.setOriginalNotificationId(5L);
        dlq.setChannel(NotificationChannel.EMAIL);
        dlq.setRecipient("dlq@oenexa.org");
        dlq.setPayload("Payload content");
        dlq.setRetryCount(3);
        dlq.setFailureReason("Provider unavailable");
        dlq.setResolved(true);

        assertEquals(30L, dlq.getId());
        assertEquals("DLQ-TEST", dlq.getDlqId());
        assertEquals(5L, dlq.getOriginalNotificationId());
        assertEquals(NotificationChannel.EMAIL, dlq.getChannel());
        assertEquals("dlq@oenexa.org", dlq.getRecipient());
        assertEquals("Payload content", dlq.getPayload());
        assertEquals(3, dlq.getRetryCount());
        assertEquals("Provider unavailable", dlq.getFailureReason());
        assertTrue(dlq.getResolved());

        DlqRecordEntity built = DlqRecordEntity.builder()
                .dlqId("DLQ-BUILT")
                .resolved(false)
                .build();
        assertNotNull(built);
        assertFalse(built.getResolved());
    }

    @Test
    @DisplayName("Test DTOs getters, setters, builders, equals, hashCode, toString")
    void testDtos() {
        NotificationResponse oldResp = new NotificationResponse("id1", "status1");
        assertEquals("id1", oldResp.getId());
        assertEquals("status1", oldResp.getStatus());
        assertNotNull(NotificationResponse.builder().id("id2").status("ok").build());

        SendNotificationRequest req = SendNotificationRequest.builder()
                .userId(1L)
                .channel(NotificationChannel.EMAIL)
                .recipient("test@oenexa.org")
                .subject("Subj")
                .template(NotificationTemplate.OTP_VERIFICATION)
                .variables(Map.of("code", "123"))
                .rawContent("raw")
                .build();
        assertEquals(1L, req.getUserId());
        assertEquals(NotificationChannel.EMAIL, req.getChannel());
        assertEquals("test@oenexa.org", req.getRecipient());
        assertEquals("Subj", req.getSubject());
        assertEquals(NotificationTemplate.OTP_VERIFICATION, req.getTemplate());
        assertEquals("123", req.getVariables().get("code"));
        assertEquals("raw", req.getRawContent());
        assertNotNull(req.toString());
        assertEquals(req, SendNotificationRequest.builder()
                .userId(1L)
                .channel(NotificationChannel.EMAIL)
                .recipient("test@oenexa.org")
                .subject("Subj")
                .template(NotificationTemplate.OTP_VERIFICATION)
                .variables(Map.of("code", "123"))
                .rawContent("raw")
                .build());

        SendNotificationResponse resp = SendNotificationResponse.builder()
                .id(1L)
                .uuid("u1")
                .userId(2L)
                .channel(NotificationChannel.SMS)
                .recipient("+111")
                .subject("Subj")
                .renderedContent("body")
                .status(NotificationStatus.SENT)
                .providerUsed("TWILIO")
                .retryCount(0)
                .dlqReason(null)
                .createdAt(LocalDateTime.now())
                .build();
        assertEquals(1L, resp.getId());
        assertEquals("u1", resp.getUuid());
        assertNotNull(resp.toString());

        TemplateRenderRequest renderReq = TemplateRenderRequest.builder()
                .template(NotificationTemplate.OTP_VERIFICATION)
                .variables(Map.of("code", "456"))
                .rawTemplate("raw")
                .build();
        assertEquals(NotificationTemplate.OTP_VERIFICATION, renderReq.getTemplate());
        assertEquals("raw", renderReq.getRawTemplate());

        TemplateRenderResponse renderResp = TemplateRenderResponse.builder()
                .subject("sub")
                .renderedBody("body")
                .build();
        assertEquals("sub", renderResp.getSubject());
        assertEquals("body", renderResp.getRenderedBody());

        DlqRecordDto dlqDto = DlqRecordDto.builder()
                .id(1L)
                .dlqId("DLQ-1")
                .originalNotificationId(2L)
                .channel(NotificationChannel.EMAIL)
                .recipient("rec@oenexa.org")
                .payload("pay")
                .retryCount(1)
                .failureReason("fail")
                .resolved(false)
                .createdAt(LocalDateTime.now())
                .build();
        assertEquals("DLQ-1", dlqDto.getDlqId());
        assertFalse(dlqDto.getResolved());
    }

    @Test
    @DisplayName("Test Configurations and Application main class")
    void testConfigsAndApp() {
        EmailConfig emailConfig = new EmailConfig();
        assertNotNull(emailConfig);

        SmsConfig smsConfig = new SmsConfig();
        assertNotNull(smsConfig);

        NotificationServiceApplication app = new NotificationServiceApplication();
        assertNotNull(app);
    }
}
