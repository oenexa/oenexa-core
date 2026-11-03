package org.oenexa.notification.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.notification.dto.DlqRecordDto;
import org.oenexa.notification.dto.SendNotificationRequest;
import org.oenexa.notification.dto.SendNotificationResponse;
import org.oenexa.notification.dto.TemplateRenderRequest;
import org.oenexa.notification.dto.TemplateRenderResponse;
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
import org.oenexa.notification.service.impl.EmailServiceImpl;
import org.oenexa.notification.service.impl.NotificationServiceImpl;
import org.oenexa.notification.service.impl.PushNotificationServiceImpl;
import org.oenexa.notification.service.impl.SmsServiceImpl;
import org.oenexa.notification.template.NotificationTemplate;
import org.oenexa.notification.template.TemplateEngine;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("NotificationController BDD Test Suite - Zero Mockito")
class NotificationControllerTest {

    private NotificationController controller;
    private NotificationServiceImpl notificationService;
    private PrimaryEmailProvider primaryEmailProvider;
    private FallbackEmailProvider fallbackEmailProvider;

    @BeforeEach
    void setUp() {
        TemplateEngine templateEngine = new TemplateEngine();
        primaryEmailProvider = new PrimaryEmailProvider();
        fallbackEmailProvider = new FallbackEmailProvider();
        InMemoryEmailLogRepository emailLogRepo = new InMemoryEmailLogRepository();
        EmailServiceImpl emailService = new EmailServiceImpl(primaryEmailProvider, fallbackEmailProvider, emailLogRepo);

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

        controller = new NotificationController(notificationService);
    }

    @Test
    @DisplayName("Given default constructor, When instantiated, Then controller is not null")
    void testDefaultConstructor() {
        NotificationController defaultController = new NotificationController();
        assertNotNull(defaultController);
    }

    @Test
    @DisplayName("Given valid SendNotificationRequest, When sendNotification called, Then return 201 CREATED with ApiResponse")
    void testSendNotificationEndpoint_Success() {
        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(1L)
                .channel(NotificationChannel.EMAIL)
                .recipient("test@oenexa.org")
                .template(NotificationTemplate.OTP_VERIFICATION)
                .variables(Map.of("code", "771829", "ttlMinutes", 5))
                .build();

        ResponseEntity<ApiResponse<SendNotificationResponse>> response = controller.sendNotification(request);

        assertNotNull(response);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals("Notification processed successfully", response.getBody().getMessage());

        SendNotificationResponse data = response.getBody().getData();
        assertNotNull(data);
        assertEquals(NotificationStatus.SENT, data.getStatus());
        assertEquals("AWS_SES", data.getProviderUsed());
        assertNotNull(data.getId());
    }

    @Test
    @DisplayName("Given TemplateRenderRequest, When renderTemplate called, Then return 200 OK with ApiResponse")
    void testRenderTemplateEndpoint_Success() {
        TemplateRenderRequest request = TemplateRenderRequest.builder()
                .template(NotificationTemplate.DEPOSIT_CONFIRMED)
                .variables(Map.of("amount", "100", "currency", "USDT", "txHash", "0x12345"))
                .build();

        ResponseEntity<ApiResponse<TemplateRenderResponse>> response = controller.renderTemplate(request);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());

        TemplateRenderResponse data = response.getBody().getData();
        assertNotNull(data);
        assertEquals("Deposit Confirmed", data.getSubject());
        assertTrue(data.getRenderedBody().contains("100 USDT"));
    }

    @Test
    @DisplayName("Given DLQ records, When getDlqRecords called, Then return 200 OK with list")
    void testGetDlqRecordsEndpoint() {
        // Trigger a DLQ item by failing all email providers
        primaryEmailProvider.setSimulateFailure(true);
        fallbackEmailProvider.setSimulateFailure(true);

        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(99L)
                .channel(NotificationChannel.EMAIL)
                .recipient("fail@oenexa.org")
                .rawContent("Fail Content")
                .build();
        controller.sendNotification(request);

        ResponseEntity<ApiResponse<List<DlqRecordDto>>> response = controller.getDlqRecords();

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().getData().size());
    }

    @Test
    @DisplayName("Given DLQ record ID, When reprocess called, Then return 200 OK with boolean result")
    void testReprocessDlqEndpoint() {
        primaryEmailProvider.setSimulateFailure(true);
        fallbackEmailProvider.setSimulateFailure(true);

        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(99L)
                .channel(NotificationChannel.EMAIL)
                .recipient("reprocess_ctrl@oenexa.org")
                .rawContent("Fail Content")
                .build();
        controller.sendNotification(request);

        String dlqId = controller.getDlqRecords().getBody().getData().get(0).getDlqId();

        // Restore provider so reprocess succeeds
        fallbackEmailProvider.setSimulateFailure(false);

        ResponseEntity<ApiResponse<Boolean>> response = controller.reprocessDlq(dlqId);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody().isSuccess());
        assertTrue(response.getBody().getData());
    }

    @Test
    @DisplayName("Given existing notification ID, When getNotificationById called, Then return 200 OK with notification")
    void testGetNotificationByIdEndpoint() {
        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(55L)
                .channel(NotificationChannel.SMS)
                .recipient("+15555555555")
                .rawContent("SMS Hello")
                .build();
        ResponseEntity<ApiResponse<SendNotificationResponse>> created = controller.sendNotification(request);
        Long id = created.getBody().getData().getId();

        ResponseEntity<ApiResponse<SendNotificationResponse>> fetched = controller.getNotificationById(id);

        assertNotNull(fetched);
        assertEquals(HttpStatus.OK, fetched.getStatusCode());
        assertEquals(id, fetched.getBody().getData().getId());
    }

    @Test
    @DisplayName("Given user ID, When getNotificationsByUserId called, Then return 200 OK with user notifications")
    void testGetNotificationsByUserIdEndpoint() {
        SendNotificationRequest request = SendNotificationRequest.builder()
                .userId(88L)
                .channel(NotificationChannel.EMAIL)
                .recipient("user88@oenexa.org")
                .rawContent("Email 88")
                .build();
        controller.sendNotification(request);

        ResponseEntity<ApiResponse<List<SendNotificationResponse>>> fetched = controller.getNotificationsByUserId(88L);

        assertNotNull(fetched);
        assertEquals(HttpStatus.OK, fetched.getStatusCode());
        assertEquals(1, fetched.getBody().getData().size());
        assertEquals(88L, fetched.getBody().getData().get(0).getUserId());
    }
}
