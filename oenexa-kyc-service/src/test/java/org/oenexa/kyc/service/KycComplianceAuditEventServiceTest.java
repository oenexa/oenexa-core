package org.oenexa.kyc.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.kyc.service.KycComplianceAuditEventService.SignedKycAuditEvent;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("KycComplianceAuditEventService SHA3-256 BDD Test Suite")
class KycComplianceAuditEventServiceTest {

    @Test
    @DisplayName("Given KYC tier approval decision, When audit record created and verified, Then validates SHA3-256 digest and rejects tampering")
    void givenKycDecision_whenRecordedAndVerified_thenDetectsTampering() {
        // Given
        KycComplianceAuditEventService service = new KycComplianceAuditEventService();
        UUID customerId = UUID.randomUUID();

        // When
        SignedKycAuditEvent event = service.recordDecision(customerId, "tier2", "approved", "officer-7", "DOCS_VERIFIED");

        // Then
        assertEquals("TIER2", event.kycTier());
        assertEquals("APPROVED", event.decision());
        assertEquals(64, event.sha3SignatureDigest().length());
        assertTrue(service.verifyDecisionDigest(event));

        // Tampered decision fails verification
        SignedKycAuditEvent tampered = new SignedKycAuditEvent(
                event.auditEventId(), event.customerId(), "TIER3", event.decision(),
                event.reviewerId(), event.reasonCode(), event.sha3SignatureDigest(), event.recordedAt()
        );
        assertFalse(service.verifyDecisionDigest(tampered));
        assertFalse(service.verifyDecisionDigest(null));
        assertThrows(IllegalArgumentException.class, () -> service.recordDecision(null, "TIER1", "APPROVED", "rev", null));
    }
}
