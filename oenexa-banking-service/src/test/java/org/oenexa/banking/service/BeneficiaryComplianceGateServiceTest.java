package org.oenexa.banking.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.banking.service.BeneficiaryComplianceGateService.PayoutComplianceRequest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BeneficiaryComplianceGateService Golden Rule BDD Test Suite")
class BeneficiaryComplianceGateServiceTest {

    @Test
    @DisplayName("Given verified beneficiary payout within cap, When evaluated, Then approves; rejects any compliance failure")
    void givenPayoutRequests_whenEvaluated_thenEnforcesGoldenRule() {
        // Given
        BeneficiaryComplianceGateService gate = new BeneficiaryComplianceGateService();

        // Approved
        var ok = gate.evaluatePayout(new PayoutComplianceRequest(
                "user-1", "bene-1", "APPROVED", true, true, true, new BigDecimal("25000.00")
        ));
        assertTrue(ok.approved());
        assertEquals("APPROVED", ok.reasonCode());

        // Rejections
        assertEquals("MISSING_PARTICIPANT_ID", gate.evaluatePayout(null).reasonCode());
        assertEquals("MISSING_PARTICIPANT_ID", gate.evaluatePayout(new PayoutComplianceRequest(null, "b", "APPROVED", true, true, true, BigDecimal.TEN)).reasonCode());
        assertEquals("MISSING_PARTICIPANT_ID", gate.evaluatePayout(new PayoutComplianceRequest("u", "  ", "APPROVED", true, true, true, BigDecimal.TEN)).reasonCode());
        assertEquals("KYC_APPROVAL_REQUIRED", gate.evaluatePayout(new PayoutComplianceRequest("u", "b", null, true, true, true, BigDecimal.TEN)).reasonCode());
        assertEquals("KYC_APPROVAL_REQUIRED", gate.evaluatePayout(new PayoutComplianceRequest("u", "b", "PENDING", true, true, true, BigDecimal.TEN)).reasonCode());
        assertEquals("SANCTIONS_BLOCKED", gate.evaluatePayout(new PayoutComplianceRequest("u", "b", "VERIFIED", false, true, true, BigDecimal.TEN)).reasonCode());
        assertEquals("PEP_ENHANCED_DUE_DILIGENCE_REQUIRED", gate.evaluatePayout(new PayoutComplianceRequest("u", "b", "VERIFIED", true, false, true, BigDecimal.TEN)).reasonCode());
        assertEquals("AML_REVIEW_REQUIRED", gate.evaluatePayout(new PayoutComplianceRequest("u", "b", "VERIFIED", true, true, false, BigDecimal.TEN)).reasonCode());
        assertEquals("INVALID_PAYOUT_AMOUNT", gate.evaluatePayout(new PayoutComplianceRequest("u", "b", "VERIFIED", true, true, true, null)).reasonCode());
        assertEquals("INVALID_PAYOUT_AMOUNT", gate.evaluatePayout(new PayoutComplianceRequest("u", "b", "VERIFIED", true, true, true, BigDecimal.ZERO)).reasonCode());
        assertEquals("PAYOUT_LIMIT_EXCEEDED", gate.evaluatePayout(new PayoutComplianceRequest("u", "b", "VERIFIED", true, true, true, new BigDecimal("500000.00"))).reasonCode());
    }
}
