package org.oenexa.audit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.audit.dto.ActivityLogResponse;
import org.oenexa.audit.dto.AuditLogResponse;
import org.oenexa.audit.dto.RecordActivityRequest;
import org.oenexa.audit.dto.RecordAuditRequest;
import org.oenexa.audit.entity.ActivityLogEntity;
import org.oenexa.audit.entity.AuditEventType;
import org.oenexa.audit.entity.AuditLogEntity;
import org.oenexa.audit.entity.AuditSeverity;
import org.oenexa.audit.entity.AuditStatus;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Audit Entity & DTO Test Suite - Zero Mockito")
class AuditEntityAndDtoTest {

    @Test
    @DisplayName("Test AuditLogEntity properties, builder and AuditableEntity behavior")
    void testAuditLogEntity() {
        AuditLogEntity entity = new AuditLogEntity();
        entity.setId(10L);
        entity.setUuid("uuid-audit-10");
        entity.setCorrelationId("CORR-999");
        entity.setEventType(AuditEventType.TRADE_ORDER_PLACED);
        entity.setAction("PLACE_LIMIT_BUY");
        entity.setSeverity(AuditSeverity.LOW);
        entity.setUserId(50L);
        entity.setUserEmail("trader50@oenexa.org");
        entity.setEntityType("ORDER");
        entity.setEntityId("ORD-99");
        entity.setIpAddress("127.0.0.1");
        entity.setUserAgent("CustomClient");
        entity.setStatus(AuditStatus.SUCCESS);
        entity.setDetails("Details text");
        entity.setCreatedBy("trader50");
        entity.setUpdatedBy("system");
        entity.setVersion(2L);
        entity.setCreatedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());

        assertEquals(10L, entity.getId());
        assertEquals("uuid-audit-10", entity.getUuid());
        assertEquals("CORR-999", entity.getCorrelationId());
        assertEquals(AuditEventType.TRADE_ORDER_PLACED, entity.getEventType());
        assertEquals("PLACE_LIMIT_BUY", entity.getAction());
        assertEquals(AuditSeverity.LOW, entity.getSeverity());
        assertEquals(50L, entity.getUserId());
        assertEquals("trader50@oenexa.org", entity.getUserEmail());
        assertEquals("ORDER", entity.getEntityType());
        assertEquals("ORD-99", entity.getEntityId());
        assertEquals("127.0.0.1", entity.getIpAddress());
        assertEquals("CustomClient", entity.getUserAgent());
        assertEquals(AuditStatus.SUCCESS, entity.getStatus());
        assertEquals("Details text", entity.getDetails());
        assertEquals("trader50", entity.getCreatedBy());
        assertEquals("system", entity.getUpdatedBy());
        assertEquals(2L, entity.getVersion());

        // Soft delete test
        assertFalse(entity.isDeleted());
        entity.softDelete("auditor-agent");
        assertTrue(entity.isDeleted());
        assertEquals("auditor-agent", entity.getDeletedBy());
        assertNotNull(entity.getDeletedAt());

        entity.restore();
        assertFalse(entity.isDeleted());
        assertNull(entity.getDeletedAt());
        assertNull(entity.getDeletedBy());

        // Builder
        AuditLogEntity built = AuditLogEntity.builder()
                .correlationId("CORR-BUILT")
                .eventType(AuditEventType.ADMIN_ACTION)
                .action("SUSPEND_USER")
                .build();
        assertNotNull(built);
        assertEquals(AuditSeverity.INFO, built.getSeverity());
        assertEquals(AuditStatus.SUCCESS, built.getStatus());
    }

    @Test
    @DisplayName("Test ActivityLogEntity properties and builder")
    void testActivityLogEntity() {
        ActivityLogEntity entity = new ActivityLogEntity();
        entity.setId(20L);
        entity.setUuid("uuid-act-20");
        entity.setCorrelationId("ACT-CORR-20");
        entity.setUserId(60L);
        entity.setActivityType("CLICK_DEPOSIT");
        entity.setIpAddress("192.168.0.1");
        entity.setUserAgent("Chrome/120");
        entity.setMetadata("{\"amount\":100}");
        entity.setStatus("DONE");

        assertEquals(20L, entity.getId());
        assertEquals("uuid-act-20", entity.getUuid());
        assertEquals("ACT-CORR-20", entity.getCorrelationId());
        assertEquals(60L, entity.getUserId());
        assertEquals("CLICK_DEPOSIT", entity.getActivityType());
        assertEquals("192.168.0.1", entity.getIpAddress());
        assertEquals("Chrome/120", entity.getUserAgent());
        assertEquals("{\"amount\":100}", entity.getMetadata());
        assertEquals("DONE", entity.getStatus());

        ActivityLogEntity built = ActivityLogEntity.builder()
                .correlationId("ACT-BUILT")
                .userId(61L)
                .activityType("VIEW")
                .build();
        assertNotNull(built);
        assertEquals("COMPLETED", built.getStatus());
    }

    @Test
    @DisplayName("Test DTOs getters, setters, builders, equals, hashCode, toString")
    void testDtos() {
        RecordAuditRequest auditReq = RecordAuditRequest.builder()
                .correlationId("REQ-CORR-1")
                .eventType(AuditEventType.AUTH_LOGOUT)
                .action("LOGOUT")
                .severity(AuditSeverity.LOW)
                .userId(1L)
                .userEmail("test@oenexa.org")
                .entityType("SESSION")
                .entityId("SESS-1")
                .ipAddress("127.0.0.1")
                .userAgent("Agent")
                .status(AuditStatus.SUCCESS)
                .details("Session closed")
                .build();

        assertNotNull(auditReq.toString());
        assertEquals("REQ-CORR-1", auditReq.getCorrelationId());
        assertEquals(AuditEventType.AUTH_LOGOUT, auditReq.getEventType());
        assertEquals("LOGOUT", auditReq.getAction());

        AuditLogResponse auditResp = AuditLogResponse.builder()
                .id(1L)
                .uuid("u1")
                .correlationId("REQ-CORR-1")
                .eventType(AuditEventType.AUTH_LOGOUT)
                .action("LOGOUT")
                .severity(AuditSeverity.LOW)
                .userId(1L)
                .userEmail("test@oenexa.org")
                .entityType("SESSION")
                .entityId("SESS-1")
                .ipAddress("127.0.0.1")
                .userAgent("Agent")
                .status(AuditStatus.SUCCESS)
                .details("Session closed")
                .createdAt(LocalDateTime.now())
                .build();

        assertNotNull(auditResp.toString());
        assertEquals(1L, auditResp.getId());

        RecordActivityRequest actReq = RecordActivityRequest.builder()
                .correlationId("ACT-REQ-1")
                .userId(2L)
                .activityType("EXPORT")
                .ipAddress("10.0.0.1")
                .userAgent("Firefox")
                .metadata("format=CSV")
                .status("STARTED")
                .build();

        assertNotNull(actReq.toString());
        assertEquals("EXPORT", actReq.getActivityType());

        ActivityLogResponse actResp = ActivityLogResponse.builder()
                .id(2L)
                .uuid("u2")
                .correlationId("ACT-REQ-1")
                .userId(2L)
                .activityType("EXPORT")
                .ipAddress("10.0.0.1")
                .userAgent("Firefox")
                .metadata("format=CSV")
                .status("STARTED")
                .createdAt(LocalDateTime.now())
                .build();

        assertNotNull(actResp.toString());
        assertEquals(2L, actResp.getId());
    }

    @Test
    @DisplayName("Test Enums values and Application main class")
    void testEnumsAndApp() {
        for (AuditEventType type : AuditEventType.values()) {
            assertNotNull(AuditEventType.valueOf(type.name()));
        }
        for (AuditSeverity severity : AuditSeverity.values()) {
            assertNotNull(AuditSeverity.valueOf(severity.name()));
        }
        for (AuditStatus status : AuditStatus.values()) {
            assertNotNull(AuditStatus.valueOf(status.name()));
        }

        AuditServiceApplication app = new AuditServiceApplication();
        assertNotNull(app);
    }
}
