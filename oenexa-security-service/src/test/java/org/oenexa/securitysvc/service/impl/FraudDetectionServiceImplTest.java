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

@DisplayName("FraudDetectionServiceImpl BDD Test Suite")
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
    @DisplayName("Given critical high-value transaction, When evaluateTransaction is called, Then return FLAGGED with CRITICAL/HIGH risk")
    void testEvaluateTransactionFlagged() {
        // Given & When
        FraudAlertResponse response = service.evaluateTransaction("user-100", "tx-999", new BigDecimal("250000.00"));

        // Then
        assertNotNull(response);
        assertEquals("FLAGGED", response.getStatus());
        assertEquals("HIGH", response.getRiskLevel());
        assertTrue(response.getReason().contains("HIGH_VALUE_THRESHOLD"));
        assertNotNull(response.getId());
        assertEquals(1, fraudEventRepository.count());
    }

    @Test
    @DisplayName("Given elevated velocity and high-value transaction, When evaluateTransaction runs, Then escalate risk score capped at 100")
    void testEvaluateTransactionVelocityAndElevatedBranches() {
        // Given: 3 security events for user -> velocity anomaly + elevated amount + critical amount cap
        service.recordSecurityEvent("vel-user", "MFA_FAILURE", "10.0.0.1", "dev-1");
        service.recordSecurityEvent("vel-user", "MFA_FAILURE", "10.0.0.1", "dev-1");
        service.recordSecurityEvent("vel-user", "SUSPICIOUS_LOGIN", "10.0.0.1", "dev-1");
        service.recordSecurityEvent("other-user", "LOGIN", "10.0.0.2", "dev-2");

        // When
        FraudAlertResponse elevated = service.evaluateTransaction("vel-user", "tx-el", new BigDecimal("30000.00"));
        FraudAlertResponse cappedCritical = service.evaluateTransaction("vel-user", "tx-crit", new BigDecimal("150000.00"));

        // Then
        assertEquals("FLAGGED", elevated.getStatus());
        assertTrue(elevated.getReason().contains("ELEVATED_AMOUNT"));
        assertTrue(elevated.getReason().contains("VELOCITY_ANOMALY"));
        assertEquals("CRITICAL", cappedCritical.getRiskLevel());
        assertEquals(new BigDecimal("100.00"), cappedCritical.getFraudScore());
    }

    @Test
    @DisplayName("Given normal transaction or null amount, When evaluateTransaction is called, Then return APPROVED status")
    void testEvaluateTransactionApproved() {
        // Given & When
        FraudAlertResponse resp1 = service.evaluateTransaction("user-100", "tx-1", new BigDecimal("150.00"));
        FraudAlertResponse resp2 = service.evaluateTransaction("user-100", "tx-2", null);

        // Then
        assertEquals("APPROVED", resp1.getStatus());
        assertEquals("LOW", resp1.getRiskLevel());
        assertEquals("WITHIN_POLICY", resp1.getReason());
        assertEquals("APPROVED", resp2.getStatus());
    }

    @Test
    @DisplayName("Given medium-risk transaction without critical value, When evaluated, Then classify MEDIUM risk")
    void testEvaluateTransactionMediumRisk() {
        // Given: elevated amount without prior velocity anomaly => 10 + 35 = 45 (MEDIUM)
        // When
        FraudAlertResponse resp = service.evaluateTransaction("clean-user", "tx-med", new BigDecimal("30000.00"));

        // Then
        assertEquals("APPROVED", resp.getStatus());
        assertEquals("MEDIUM", resp.getRiskLevel());
    }

    @Test
    @DisplayName("Given invalid userId, transactionId, or negative amount, When evaluateTransaction called, Then throw IllegalArgumentException")
    void testEvaluateTransactionValidation() {
        assertThrows(IllegalArgumentException.class, () -> service.evaluateTransaction(null, "tx-1", BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class, () -> service.evaluateTransaction("   ", "tx-1", BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class, () -> service.evaluateTransaction("user-1", null, BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class, () -> service.evaluateTransaction("user-1", "   ", BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class, () -> service.evaluateTransaction("user-1", "tx-1", new BigDecimal("-1.00")));
    }

    @Test
    @DisplayName("Given valid security event, When recordSecurityEvent is called, Then persist with resolved severity")
    void testRecordSecurityEventSuccess() {
        // When
        SecurityEventResponse highEvt = service.recordSecurityEvent("user-55", "suspicious_login", "10.0.0.1", "dev-mobile");
        SecurityEventResponse infoEvt = service.recordSecurityEvent("user-55", "password_changed", "10.0.0.1", "dev-mobile");

        // Then
        assertEquals("SUSPICIOUS_LOGIN", highEvt.getEventType());
        assertEquals("HIGH", highEvt.getSeverity());
        assertEquals("INFO", infoEvt.getSeverity());
        assertEquals(2, securityEventRepository.count());
    }

    @Test
    @DisplayName("Given null or blank userId or eventType, When recordSecurityEvent called, Then throw IllegalArgumentException")
    void testRecordSecurityEventNullChecks() {
        assertThrows(IllegalArgumentException.class, () -> service.recordSecurityEvent(null, "LOGIN", "1.1.1.1", "d1"));
        assertThrows(IllegalArgumentException.class, () -> service.recordSecurityEvent("   ", "LOGIN", "1.1.1.1", "d1"));
        assertThrows(IllegalArgumentException.class, () -> service.recordSecurityEvent("user-1", null, "1.1.1.1", "d1"));
        assertThrows(IllegalArgumentException.class, () -> service.recordSecurityEvent("user-1", "  ", "1.1.1.1", "d1"));
    }
}
