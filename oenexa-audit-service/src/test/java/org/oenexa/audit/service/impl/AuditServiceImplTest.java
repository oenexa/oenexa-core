package org.oenexa.audit.service.impl;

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

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AuditServiceImpl Test Suite - Zero Mockito")
class AuditServiceImplTest {

    private InMemoryAuditLogRepository auditLogRepository;
    private InMemoryActivityLogRepository activityLogRepository;
    private AuditServiceImpl auditService;

    @BeforeEach
    void setUp() {
        auditLogRepository = new InMemoryAuditLogRepository();
        activityLogRepository = new InMemoryActivityLogRepository();
        auditService = new AuditServiceImpl(auditLogRepository, activityLogRepository);
    }

    @Test
    @DisplayName("Given default constructor, When instantiated, Then verify null-safe behavior")
    void testDefaultConstructor() {
        AuditServiceImpl defaultService = new AuditServiceImpl();
        assertNotNull(defaultService);
        assertTrue(defaultService.getLogsByCorrelationId("CORR-1").isEmpty());
        assertTrue(defaultService.getLogsByUserId(1L).isEmpty());
        assertTrue(defaultService.getLogsBySeverity(AuditSeverity.INFO).isEmpty());
        assertTrue(defaultService.getLogsByEventType(AuditEventType.AUTH_LOGIN).isEmpty());
        assertNull(defaultService.getAuditLogById(1L));
        assertTrue(defaultService.getActivityLogsByUserId(1L).isEmpty());
        assertTrue(defaultService.getActivityLogsByCorrelationId("CORR-1").isEmpty());
    }

    @Test
    @DisplayName("Given invalid audit log requests, When recordAuditLog called, Then throw IllegalArgumentException")
    void testRecordAuditLog_Validation() {
        assertThrows(IllegalArgumentException.class, () -> auditService.recordAuditLog(null));

        RecordAuditRequest missingEventType = RecordAuditRequest.builder()
                .action("USER_LOGIN")
                .build();
        assertThrows(IllegalArgumentException.class, () -> auditService.recordAuditLog(missingEventType));

        RecordAuditRequest blankAction = RecordAuditRequest.builder()
                .eventType(AuditEventType.AUTH_LOGIN)
                .action("   ")
                .build();
        assertThrows(IllegalArgumentException.class, () -> auditService.recordAuditLog(blankAction));
    }

    @Test
    @DisplayName("Given valid RecordAuditRequest with correlation ID, When recorded, Then persist and return enriched response")
    void testRecordAuditLog_Success() {
        RecordAuditRequest request = RecordAuditRequest.builder()
                .correlationId("CORR-TRACE-999")
                .eventType(AuditEventType.TRADE_ORDER_EXECUTED)
                .action("EXECUTE_MARKET_BUY")
                .severity(AuditSeverity.MEDIUM)
                .userId(101L)
                .userEmail("trader@oenexa.org")
                .entityType("ORDER")
                .entityId("ORD-5544")
                .ipAddress("192.168.1.50")
                .userAgent("OENEXA-Client/2.1")
                .status(AuditStatus.SUCCESS)
                .details("{\"matchedPrice\": 98500.00, \"amount\": 1.5}")
                .build();

        AuditLogResponse response = auditService.recordAuditLog(request);

        assertNotNull(response);
        assertNotNull(response.getId());
        assertNotNull(response.getUuid());
        assertEquals("CORR-TRACE-999", response.getCorrelationId());
        assertEquals(AuditEventType.TRADE_ORDER_EXECUTED, response.getEventType());
        assertEquals("EXECUTE_MARKET_BUY", response.getAction());
        assertEquals(AuditSeverity.MEDIUM, response.getSeverity());
        assertEquals(101L, response.getUserId());
        assertEquals("trader@oenexa.org", response.getUserEmail());
        assertEquals("ORDER", response.getEntityType());
        assertEquals("ORD-5544", response.getEntityId());
        assertEquals("192.168.1.50", response.getIpAddress());
        assertEquals("OENEXA-Client/2.1", response.getUserAgent());
        assertEquals(AuditStatus.SUCCESS, response.getStatus());
        assertTrue(response.getDetails().contains("98500.00"));
        assertNotNull(response.getCreatedAt());
    }

    @Test
    @DisplayName("Given RecordAuditRequest without correlation ID, When recorded, Then auto-generate correlation ID and default severity")
    void testRecordAuditLog_AutoGenerateCorrelationId() {
        RecordAuditRequest request = RecordAuditRequest.builder()
                .eventType(AuditEventType.AUTH_LOGIN)
                .action("USER_LOGIN_SUCCESS")
                .userId(202L)
                .build();

        AuditLogResponse response = auditService.recordAuditLog(request);

        assertNotNull(response);
        assertNotNull(response.getCorrelationId());
        assertTrue(response.getCorrelationId().startsWith("CORR-"));
        assertEquals(AuditSeverity.INFO, response.getSeverity());
        assertEquals(AuditStatus.SUCCESS, response.getStatus());
    }

    @Test
    @DisplayName("Given RecordAuditRequest with null severity and status, When recorded, Then default severity and status are assigned")
    void testRecordAuditLog_NullSeverityAndStatus() {
        RecordAuditRequest request = new RecordAuditRequest();
        request.setEventType(AuditEventType.AUTH_LOGIN);
        request.setAction("LOGIN_WITH_NULLS");
        request.setSeverity(null);
        request.setStatus(null);

        AuditLogResponse response = auditService.recordAuditLog(request);
        assertNotNull(response);
        assertEquals(AuditSeverity.INFO, response.getSeverity());
        assertEquals(AuditStatus.SUCCESS, response.getStatus());
    }

    @Test
    @DisplayName("Given invalid activity log requests, When recordActivityLog called, Then throw IllegalArgumentException")
    void testRecordActivityLog_Validation() {
        assertThrows(IllegalArgumentException.class, () -> auditService.recordActivityLog(null));

        RecordActivityRequest missingUser = RecordActivityRequest.builder()
                .activityType("VIEW_DASHBOARD")
                .build();
        assertThrows(IllegalArgumentException.class, () -> auditService.recordActivityLog(missingUser));

        RecordActivityRequest blankActivity = RecordActivityRequest.builder()
                .userId(1L)
                .activityType("   ")
                .build();
        assertThrows(IllegalArgumentException.class, () -> auditService.recordActivityLog(blankActivity));
    }

    @Test
    @DisplayName("Given valid RecordActivityRequest, When recorded, Then persist and return response")
    void testRecordActivityLog_Success() {
        RecordActivityRequest request = RecordActivityRequest.builder()
                .correlationId("ACT-CORR-111")
                .userId(303L)
                .activityType("VIEW_ORDERBOOK")
                .ipAddress("10.0.0.1")
                .userAgent("Mozilla/5.0")
                .metadata("{\"symbol\":\"BTC/USDT\"}")
                .status("PROCESSED")
                .build();

        ActivityLogResponse response = auditService.recordActivityLog(request);

        assertNotNull(response);
        assertNotNull(response.getId());
        assertEquals("ACT-CORR-111", response.getCorrelationId());
        assertEquals(303L, response.getUserId());
        assertEquals("VIEW_ORDERBOOK", response.getActivityType());
        assertEquals("10.0.0.1", response.getIpAddress());
        assertEquals("Mozilla/5.0", response.getUserAgent());
        assertEquals("PROCESSED", response.getStatus());
        assertTrue(response.getMetadata().contains("BTC/USDT"));
        assertNotNull(response.getCreatedAt());
    }

    @Test
    @DisplayName("Given RecordActivityRequest without correlation ID, When recorded, Then auto-generate correlation ID")
    void testRecordActivityLog_AutoCorrelationId() {
        RecordActivityRequest request = RecordActivityRequest.builder()
                .userId(304L)
                .activityType("EXPORT_STATEMENT")
                .build();

        ActivityLogResponse response = auditService.recordActivityLog(request);

        assertNotNull(response);
        assertNotNull(response.getCorrelationId());
        assertTrue(response.getCorrelationId().startsWith("ACT-CORR-"));
        assertEquals("COMPLETED", response.getStatus());
    }

    @Test
    @DisplayName("Given persisted logs, When queried by correlation ID, user ID, severity, and event type, Then return matching records")
    void testQueries_Success() {
        RecordAuditRequest req1 = RecordAuditRequest.builder()
                .correlationId("TRACE-ALPHA")
                .eventType(AuditEventType.WALLET_WITHDRAWAL)
                .action("INITIATE_WITHDRAWAL")
                .severity(AuditSeverity.HIGH)
                .userId(777L)
                .build();

        RecordAuditRequest req2 = RecordAuditRequest.builder()
                .correlationId("TRACE-ALPHA")
                .eventType(AuditEventType.SECURITY_BREACH_DETECTED)
                .action("SUSPICIOUS_IP_DETECTED")
                .severity(AuditSeverity.CRITICAL)
                .userId(777L)
                .build();

        AuditLogResponse resp1 = auditService.recordAuditLog(req1);
        auditService.recordAuditLog(req2);

        List<AuditLogResponse> byCorrelation = auditService.getLogsByCorrelationId("TRACE-ALPHA");
        assertEquals(2, byCorrelation.size());

        List<AuditLogResponse> byUser = auditService.getLogsByUserId(777L);
        assertEquals(2, byUser.size());

        List<AuditLogResponse> bySeverity = auditService.getLogsBySeverity(AuditSeverity.CRITICAL);
        assertEquals(1, bySeverity.size());
        assertEquals(AuditEventType.SECURITY_BREACH_DETECTED, bySeverity.get(0).getEventType());

        List<AuditLogResponse> byType = auditService.getLogsByEventType(AuditEventType.WALLET_WITHDRAWAL);
        assertEquals(1, byType.size());

        AuditLogResponse single = auditService.getAuditLogById(resp1.getId());
        assertEquals(resp1.getId(), single.getId());
    }

    @Test
    @DisplayName("Given non-existent audit log ID, When getAuditLogById called, Then throw IllegalArgumentException")
    void testGetAuditLogById_NotFound() {
        assertThrows(IllegalArgumentException.class, () -> auditService.getAuditLogById(9999L));
    }

    @Test
    @DisplayName("Given activity logs, When queried by user ID and correlation ID, Then return matching list")
    void testActivityQueries() {
        RecordActivityRequest act1 = RecordActivityRequest.builder()
                .correlationId("ACT-TRACE-1")
                .userId(888L)
                .activityType("LOGIN_ATTEMPT")
                .build();

        RecordActivityRequest act2 = RecordActivityRequest.builder()
                .correlationId("ACT-TRACE-2")
                .userId(888L)
                .activityType("PASSWORD_CHANGE")
                .build();

        auditService.recordActivityLog(act1);
        auditService.recordActivityLog(act2);

        List<ActivityLogResponse> userActivities = auditService.getActivityLogsByUserId(888L);
        assertEquals(2, userActivities.size());

        List<ActivityLogResponse> corrActivities = auditService.getActivityLogsByCorrelationId("ACT-TRACE-1");
        assertEquals(1, corrActivities.size());
    }
}

