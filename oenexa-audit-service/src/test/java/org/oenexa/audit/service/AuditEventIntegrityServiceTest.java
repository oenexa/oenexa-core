package org.oenexa.audit.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.audit.service.AuditEventIntegrityService.AuditChainEntry;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AuditEventIntegrityService SHA3-256 BDD Test Suite")
class AuditEventIntegrityServiceTest {

    @Test
    @DisplayName("Given sequential audit events, When SHA3-256 hash-chained, Then verifies intact chain and rejects any tampering")
    void givenSequentialAuditEvents_whenVerified_thenDetectsTampering() {
        // Given
        AuditEventIntegrityService service = new AuditEventIntegrityService();
        AuditChainEntry raw1 = new AuditChainEntry("evt-1", "admin-1", "PROMOTE_GA", "launch", "2026-12-24T00:00:00Z", null);
        String h1 = service.computeAuditHash(null, raw1);
        AuditChainEntry e1 = new AuditChainEntry("evt-1", "admin-1", "PROMOTE_GA", "launch", "2026-12-24T00:00:00Z", h1);

        AuditChainEntry raw2 = new AuditChainEntry("evt-2", "user-42", "BIND_PQC_WALLET", "wallet", "2026-12-24T00:01:00Z", null);
        String h2 = service.computeAuditHash(h1, raw2);
        AuditChainEntry e2 = new AuditChainEntry("evt-2", "user-42", "BIND_PQC_WALLET", "wallet", "2026-12-24T00:01:00Z", h2);

        // When / Then
        assertTrue(service.verifyAuditChain(List.of(e1, e2)));
        assertTrue(service.verifyAuditChain(List.of()));
        assertTrue(service.verifyAuditChain(null));

        AuditChainEntry tampered = new AuditChainEntry("evt-2", "attacker", "BIND_PQC_WALLET", "wallet", "2026-12-24T00:01:00Z", h2);
        assertFalse(service.verifyAuditChain(List.of(e1, tampered)));
        assertThrows(IllegalArgumentException.class, () -> service.computeAuditHash(null, null));
    }
}
