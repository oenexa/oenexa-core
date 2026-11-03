package org.oenexa.audit.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.audit.dto.ActivityLogResponse;
import org.oenexa.audit.dto.AuditLogResponse;
import org.oenexa.audit.dto.RecordActivityRequest;
import org.oenexa.audit.dto.RecordAuditRequest;
import org.oenexa.audit.entity.AuditEventType;
import org.oenexa.audit.entity.AuditSeverity;
import org.oenexa.audit.entity.AuditStatus;
import org.oenexa.audit.repository.fake.InMemoryActivityLogRepository;
import org.oenexa.audit.repository.fake.InMemoryAuditLogRepository;
import org.oenexa.audit.service.impl.AuditServiceImpl;
import org.oenexa.common.dto.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AuditController BDD Test Suite - Zero Mockito")
class AuditControllerTest {

    private AuditController controller;
    private AuditServiceImpl auditService;

    @BeforeEach
    void setUp() {
        InMemoryAuditLogRepository auditRepo = new InMemoryAuditLogRepository();
        InMemoryActivityLogRepository activityRepo = new InMemoryActivityLogRepository();
        auditService = new AuditServiceImpl(auditRepo, activityRepo);
        controller = new AuditController(auditService);
    }

    @Test
    @DisplayName("Given default constructor, When instantiated, Then controller is not null")
    void testDefaultConstructor() {
        AuditController defaultController = new AuditController();
        assertNotNull(defaultController);
    }

    @Test
    @DisplayName("Given valid RecordAuditRequest, When recordAudit called, Then return 201 CREATED with ApiResponse")
    void testRecordAuditEndpoint() {
        RecordAuditRequest request = RecordAuditRequest.builder()
                .correlationId("CTRL-CORR-101")
                .eventType(AuditEventType.AUTH_LOGIN)
                .action("LOGIN_SUCCESS")
                .userId(1L)
                .build();

        ResponseEntity<ApiResponse<AuditLogResponse>> response = controller.recordAudit(request);

        assertNotNull(response);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals("Audit log recorded successfully", response.getBody().getMessage());

        AuditLogResponse data = response.getBody().getData();
        assertNotNull(data);
        assertEquals("CTRL-CORR-101", data.getCorrelationId());
        assertEquals(AuditEventType.AUTH_LOGIN, data.getEventType());
    }

    @Test
    @DisplayName("Given valid RecordActivityRequest, When recordActivity called, Then return 201 CREATED with ApiResponse")
    void testRecordActivityEndpoint() {
        RecordActivityRequest request = RecordActivityRequest.builder()
                .correlationId("ACT-CTRL-102")
                .userId(2L)
                .activityType("NAVIGATE_WALLETS")
                .build();

        ResponseEntity<ApiResponse<ActivityLogResponse>> response = controller.recordActivity(request);

        assertNotNull(response);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals("Activity log recorded successfully", response.getBody().getMessage());

        ActivityLogResponse data = response.getBody().getData();
        assertNotNull(data);
        assertEquals("NAVIGATE_WALLETS", data.getActivityType());
    }

    @Test
    @DisplayName("Given correlation ID, When getLogsByCorrelationId called, Then return 200 OK with list")
    void testGetLogsByCorrelationIdEndpoint() {
        RecordAuditRequest request = RecordAuditRequest.builder()
                .correlationId("SHARED-CORR-ID")
                .eventType(AuditEventType.WALLET_DEPOSIT)
                .action("DEPOSIT_USDT")
                .userId(3L)
                .build();
        controller.recordAudit(request);

        ResponseEntity<ApiResponse<List<AuditLogResponse>>> response = controller.getLogsByCorrelationId("SHARED-CORR-ID");

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().getData().size());
    }

    @Test
    @DisplayName("Given user ID, When getLogsByUserId called, Then return 200 OK with user logs")
    void testGetLogsByUserIdEndpoint() {
        RecordAuditRequest request = RecordAuditRequest.builder()
                .eventType(AuditEventType.KYC_SUBMISSION)
                .action("SUBMIT_PASSPORT")
                .userId(4L)
                .build();
        controller.recordAudit(request);

        ResponseEntity<ApiResponse<List<AuditLogResponse>>> response = controller.getLogsByUserId(4L);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().getData().size());
    }

    @Test
    @DisplayName("Given severity, When getLogsBySeverity called, Then return 200 OK with severity logs")
    void testGetLogsBySeverityEndpoint() {
        RecordAuditRequest request = RecordAuditRequest.builder()
                .eventType(AuditEventType.SECURITY_BREACH_DETECTED)
                .action("BRUTE_FORCE_DETECTED")
                .severity(AuditSeverity.CRITICAL)
                .userId(5L)
                .build();
        controller.recordAudit(request);

        ResponseEntity<ApiResponse<List<AuditLogResponse>>> response = controller.getLogsBySeverity(AuditSeverity.CRITICAL);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().getData().size());
    }

    @Test
    @DisplayName("Given event type, When getLogsByEventType called, Then return 200 OK with event type logs")
    void testGetLogsByEventTypeEndpoint() {
        RecordAuditRequest request = RecordAuditRequest.builder()
                .eventType(AuditEventType.ADMIN_ACTION)
                .action("FREEZE_ACCOUNT")
                .userId(6L)
                .build();
        controller.recordAudit(request);

        ResponseEntity<ApiResponse<List<AuditLogResponse>>> response = controller.getLogsByEventType(AuditEventType.ADMIN_ACTION);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().getData().size());
    }

    @Test
    @DisplayName("Given audit log ID, When getAuditLogById called, Then return 200 OK with single log")
    void testGetAuditLogByIdEndpoint() {
        RecordAuditRequest request = RecordAuditRequest.builder()
                .eventType(AuditEventType.SYSTEM_CONFIGURATION_CHANGE)
                .action("UPDATE_FEES")
                .build();
        AuditLogResponse created = controller.recordAudit(request).getBody().getData();

        ResponseEntity<ApiResponse<AuditLogResponse>> response = controller.getAuditLogById(created.getId());

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(created.getId(), response.getBody().getData().getId());
    }

    @Test
    @DisplayName("Given activity logs, When getActivityLogsByUserId called, Then return 200 OK with user activity list")
    void testGetActivityLogsByUserIdEndpoint() {
        RecordActivityRequest request = RecordActivityRequest.builder()
                .userId(7L)
                .activityType("SCROLL_PAGE")
                .build();
        controller.recordActivity(request);

        ResponseEntity<ApiResponse<List<ActivityLogResponse>>> response = controller.getActivityLogsByUserId(7L);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().getData().size());
    }

    @Test
    @DisplayName("Given activity correlation ID, When getActivityLogsByCorrelationId called, Then return 200 OK")
    void testGetActivityLogsByCorrelationIdEndpoint() {
        RecordActivityRequest request = RecordActivityRequest.builder()
                .correlationId("ACT-CORR-SPECIAL")
                .userId(8L)
                .activityType("CLICK_BANNER")
                .build();
        controller.recordActivity(request);

        ResponseEntity<ApiResponse<List<ActivityLogResponse>>> response = controller.getActivityLogsByCorrelationId("ACT-CORR-SPECIAL");

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().getData().size());
    }
}
