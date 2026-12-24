package org.oenexa.oms.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.oms.service.PreTradeRiskComplianceGate.PreTradeCheckRequest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PreTradeRiskComplianceGate Golden Rule BDD Test Suite")
class PreTradeRiskComplianceGateTest {

    @Test
    @DisplayName("Given KYC/AML/Sanctions cleared user within risk and notional caps, When evaluated, Then approves; rejects any Golden Rule violation")
    void givenPreTradeRequests_whenEvaluated_thenEnforcesGoldenRule() {
        // Given
        PreTradeRiskComplianceGate gate = new PreTradeRiskComplianceGate();

        // Approved
        var ok = gate.evaluate(new PreTradeCheckRequest("u-1", "TIER2", true, true, 25, new BigDecimal("50000.00")));
        assertTrue(ok.approved());
        assertEquals("APPROVED", ok.reasonCode());

        // Violations fail closed
        assertEquals("MISSING_IDENTITY", gate.evaluate(null).reasonCode());
        assertEquals("KYC_VERIFICATION_REQUIRED", gate.evaluate(new PreTradeCheckRequest("u-1", "TIER0", true, true, 10, BigDecimal.TEN)).reasonCode());
        assertEquals("SANCTIONS_SCREENING_BLOCKED", gate.evaluate(new PreTradeCheckRequest("u-1", "TIER1", false, true, 10, BigDecimal.TEN)).reasonCode());
        assertEquals("AML_CLEARANCE_REQUIRED", gate.evaluate(new PreTradeCheckRequest("u-1", "TIER1", true, false, 10, BigDecimal.TEN)).reasonCode());
        assertEquals("RISK_SCORE_EXCEEDED", gate.evaluate(new PreTradeCheckRequest("u-1", "TIER1", true, true, 85, BigDecimal.TEN)).reasonCode());
        assertEquals("INVALID_ORDER_NOTIONAL", gate.evaluate(new PreTradeCheckRequest("u-1", "TIER1", true, true, 10, BigDecimal.ZERO)).reasonCode());
        assertEquals("ORDER_NOTIONAL_LIMIT_EXCEEDED", gate.evaluate(new PreTradeCheckRequest("u-1", "TIER3", true, true, 10, new BigDecimal("2500000.00"))).reasonCode());
    }
}
