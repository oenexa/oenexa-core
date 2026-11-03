package org.oenexa.securitysvc.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.securitysvc.dto.FraudAlertResponse;
import org.oenexa.securitysvc.dto.SecurityEventResponse;
import org.oenexa.securitysvc.repository.fake.InMemoryFraudEventRepository;
import org.oenexa.securitysvc.repository.fake.InMemorySecurityEventRepository;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class FraudDetectionServiceImplTest {

    private InMemoryFraudEventRepository fraudEventRepository;
    private InMemorySecurityEventRepository securityEventRepository;
    private FraudDetectionServiceImpl service;

    @BeforeEach
    void setUp() {
        fraudEventRepository = new InMemoryFraudEventRepository();
        securityEventRepository = new InMemorySecurityEventRepository();
        service = new FraudDetectionServiceImpl(fraudEventRepository, securityEventRepository);
    }

    @Test
    @DisplayName("Given default constructor, When methods are called, Then execute with fallback logic")
    void testDefaultConstructor() {
        FraudDetectionServiceImpl defaultService = new FraudDetectionServiceImpl();
        assertNotNull(defaultService);

        FraudAlertResponse alert = defaultService.evaluateTransaction("U1", "TX1", new BigDecimal("500"));
        assertNotNull(alert);
        assertEquals("APPROVED", alert.getStatus());

        SecurityEventResponse evt = defaultService.recordSecurityEvent("U1", "LOGIN", "127.0.0.1", "device-1");
        assertNotNull(evt);
        assertEquals("LOGIN", evt.getEventType());
    }

    @Test
    @DisplayName("Given high-value transaction, When evaluateTransaction is called, Then return FLAGGED status")
    void testEvaluateTransactionFlagged() {
        FraudAlertResponse response = service.evaluateTransaction("user-100", "tx-999", new BigDecimal("250000.00"));
        assertNotNull(response);
        assertEquals("FLAGGED", response.getStatus());
        assertNotNull(response.getId());
        assertEquals(1, fraudEventRepository.count());
    }

    @Test
    @DisplayName("Given normal transaction or null amount, When evaluateTransaction is called, Then return APPROVED status")
    void testEvaluateTransactionApproved() {
        FraudAlertResponse resp1 = service.evaluateTransaction("user-100", "tx-1", new BigDecimal("150.00"));
        assertEquals("APPROVED", resp1.getStatus());

        FraudAlertResponse resp2 = service.evaluateTransaction("user-100", "tx-2", null);
        assertEquals("APPROVED", resp2.getStatus());
    }

    @Test
    @DisplayName("Given null userId or transactionId, When evaluateTransaction is called, Then throw IllegalArgumentException")
    void testEvaluateTransactionNullChecks() {
        assertThrows(IllegalArgumentException.class, () -> service.evaluateTransaction(null, "tx-1", BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class, () -> service.evaluateTransaction("user-1", null, BigDecimal.TEN));
    }

    @Test
    @DisplayName("Given valid security event, When recordSecurityEvent is called, Then persist and return response")
    void testRecordSecurityEventSuccess() {
        SecurityEventResponse response = service.recordSecurityEvent("user-55", "SUSPICIOUS_LOGIN", "10.0.0.1", "dev-mobile");
        assertNotNull(response);
        assertEquals("SUSPICIOUS_LOGIN", response.getEventType());
        assertNotNull(response.getId());
        assertEquals(1, securityEventRepository.count());
    }

    @Test
    @DisplayName("Given null userId or eventType, When recordSecurityEvent is called, Then throw IllegalArgumentException")
    void testRecordSecurityEventNullChecks() {
        assertThrows(IllegalArgumentException.class, () -> service.recordSecurityEvent(null, "LOGIN", "1.1.1.1", "d1"));
        assertThrows(IllegalArgumentException.class, () -> service.recordSecurityEvent("user-1", null, "1.1.1.1", "d1"));
    }
}
