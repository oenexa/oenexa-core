package org.oenexa.audit.kafka.consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.audit.dto.ActivityLogResponse;
import org.oenexa.audit.dto.AuditLogResponse;
import org.oenexa.audit.dto.RecordActivityRequest;
import org.oenexa.audit.dto.RecordAuditRequest;
import org.oenexa.audit.entity.AuditEventType;
import org.oenexa.audit.repository.fake.InMemoryActivityLogRepository;
import org.oenexa.audit.repository.fake.InMemoryAuditLogRepository;
import org.oenexa.audit.service.impl.AuditServiceImpl;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AuditEventConsumer Test Suite - Zero Mockito")
class AuditEventConsumerTest {

    private AuditEventConsumer consumer;
    private AuditServiceImpl auditService;

    @BeforeEach
    void setUp() {
        InMemoryAuditLogRepository auditRepo = new InMemoryAuditLogRepository();
        InMemoryActivityLogRepository activityRepo = new InMemoryActivityLogRepository();
        auditService = new AuditServiceImpl(auditRepo, activityRepo);
        consumer = new AuditEventConsumer(auditService);
    }

    @Test
    @DisplayName("Given default constructor, When consumer instantiated, Then object is not null")
    void testDefaultConstructor() {
        AuditEventConsumer defaultConsumer = new AuditEventConsumer();
        assertNotNull(defaultConsumer);
        assertNull(defaultConsumer.consumeAuditEvent(new RecordAuditRequest()));
        assertNull(defaultConsumer.consumeActivityEvent(new RecordActivityRequest()));
    }

    @Test
    @DisplayName("Given valid RecordAuditRequest, When consumeAuditEvent called, Then record and return AuditLogResponse")
    void testConsumeAuditEvent_Success() {
        RecordAuditRequest request = RecordAuditRequest.builder()
                .correlationId("KAFKA-CORR-100")
                .eventType(AuditEventType.AUTH_LOGIN)
                .action("KAFKA_LOGIN_EVENT")
                .userId(10L)
                .build();

        AuditLogResponse response = consumer.consumeAuditEvent(request);

        assertNotNull(response);
        assertEquals("KAFKA-CORR-100", response.getCorrelationId());
        assertEquals("KAFKA_LOGIN_EVENT", response.getAction());
    }

    @Test
    @DisplayName("Given null request, When consumeAuditEvent called, Then return null")
    void testConsumeAuditEvent_NullRequest() {
        assertNull(consumer.consumeAuditEvent(null));
    }

    @Test
    @DisplayName("Given invalid request causing exception, When consumeAuditEvent called, Then catch and return null")
    void testConsumeAuditEvent_ExceptionHandling() {
        RecordAuditRequest invalid = RecordAuditRequest.builder().build(); // missing eventType
        assertNull(consumer.consumeAuditEvent(invalid));
    }

    @Test
    @DisplayName("Given valid RecordActivityRequest, When consumeActivityEvent called, Then record and return ActivityLogResponse")
    void testConsumeActivityEvent_Success() {
        RecordActivityRequest request = RecordActivityRequest.builder()
                .correlationId("KAFKA-ACT-200")
                .userId(20L)
                .activityType("KAFKA_PAGE_VIEW")
                .build();

        ActivityLogResponse response = consumer.consumeActivityEvent(request);

        assertNotNull(response);
        assertEquals("KAFKA-ACT-200", response.getCorrelationId());
        assertEquals("KAFKA_PAGE_VIEW", response.getActivityType());
    }

    @Test
    @DisplayName("Given null activity request, When consumeActivityEvent called, Then return null")
    void testConsumeActivityEvent_NullRequest() {
        assertNull(consumer.consumeActivityEvent(null));
    }

    @Test
    @DisplayName("Given invalid activity request causing exception, When consumeActivityEvent called, Then catch and return null")
    void testConsumeActivityEvent_ExceptionHandling() {
        RecordActivityRequest invalid = RecordActivityRequest.builder().build(); // missing userId
        assertNull(consumer.consumeActivityEvent(invalid));
    }
}
