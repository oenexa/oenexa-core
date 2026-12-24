package org.oenexa.settlement.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.settlement.service.SettlementReconciliationService.ReconciliationResult;
import org.oenexa.settlement.service.SettlementReconciliationService.SettlementLeg;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("SettlementReconciliationService BDD Test Suite")
class SettlementReconciliationServiceTest {

    @Test
    @DisplayName("Given balanced vs unbalanced settlement batch, When reconciled, Then verifies double-entry parity and SHA3-256 batch digest")
    void givenSettlementLegs_whenReconciled_thenDetectsParityAndDiscrepancies() {
        // Given
        SettlementReconciliationService service = new SettlementReconciliationService();
        List<SettlementLeg> balanced = List.of(
                new SettlementLeg("trd-1", "USDT", new BigDecimal("5000.00"), BigDecimal.ZERO),
                new SettlementLeg("trd-1", "USDT", BigDecimal.ZERO, new BigDecimal("5000.00"))
        );

        // When
        ReconciliationResult ok = service.reconcileBatch("batch-001", balanced);

        // Then
        assertTrue(ok.balanced());
        assertEquals(0, BigDecimal.ZERO.compareTo(ok.discrepancy()));
        assertEquals(64, ok.sha3BatchDigest().length());

        // Unbalanced batch detected
        ReconciliationResult bad = service.reconcileBatch("batch-002", List.of(
                new SettlementLeg("trd-2", "USDT", new BigDecimal("5000.00"), new BigDecimal("4995.00"))
        ));
        assertFalse(bad.balanced());
        assertEquals(0, new BigDecimal("5.00").compareTo(bad.discrepancy()));

        // Validation guards
        assertThrows(IllegalArgumentException.class, () -> service.reconcileBatch("", balanced));
        assertThrows(IllegalArgumentException.class, () -> service.reconcileBatch("b", List.of()));
        assertThrows(IllegalArgumentException.class, () -> service.reconcileBatch("b", List.of(
                new SettlementLeg("t", "USDT", new BigDecimal("-1"), BigDecimal.ZERO)
        )));
    }
}
