package org.oenexa.admin.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.admin.service.AdminImmutableAuditEmitter.ImmutableAdminAuditEvent;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("AdminImmutableAuditEmitter: SHA3-256 Hash-Chained Immutable Admin Audit Trail")
class AdminImmutableAuditEmitterTest {

    @Test
    @DisplayName("Given sequential admin actions, when emitted, then a valid SHA3-256 hash chain is formed and verified")
    void givenSequentialAdminActions_whenEmitted_thenFormsValidSha3HashChain() {
        AdminImmutableAuditEmitter emitter = new AdminImmutableAuditEmitter();

        var e1 = emitter.emit("admin-1", "LAUNCH_STAGE_UPDATED", "PUBLIC_BETA");
        var e2 = emitter.emit("admin-2", "KYC_APPROVED", null);

        assertEquals(AdminImmutableAuditEmitter.GENESIS_HASH, e1.previousHash());
        assertEquals(e1.eventHash(), e2.previousHash());
        assertEquals(64, e1.eventHash().length());
        assertEquals("", e2.target());
        assertEquals(2, emitter.getAuditLog().size());
        assertTrue(emitter.verifyChainIntegrity());

        // Tampered previousHash must fail verification
        ImmutableAdminAuditEvent badPrev = new ImmutableAdminAuditEvent(
                e2.eventId(), e2.actor(), e2.action(), e2.target(), "bad-prev", e2.eventHash(), e2.occurredAt());
        assertFalse(AdminImmutableAuditEmitter.verifyChain(List.of(e1, badPrev)));

        // Tampered eventHash must fail verification
        ImmutableAdminAuditEvent badHash = new ImmutableAdminAuditEvent(
                e1.eventId(), e1.actor(), e1.action(), e1.target(), e1.previousHash(), "bad-hash", e1.occurredAt());
        assertFalse(AdminImmutableAuditEmitter.verifyChain(List.of(badHash)));
    }

    @Test
    @DisplayName("Given blank or null actor/action, when emitting, then IllegalArgumentException is thrown")
    void givenInvalidInputs_whenEmitting_thenThrowsIllegalArgumentException() {
        AdminImmutableAuditEmitter emitter = new AdminImmutableAuditEmitter();

        assertThrows(IllegalArgumentException.class, () -> emitter.emit(null, "ACTION", "target"));
        assertThrows(IllegalArgumentException.class, () -> emitter.emit("   ", "ACTION", "target"));
        assertThrows(IllegalArgumentException.class, () -> emitter.emit("admin", null, "target"));
        assertThrows(IllegalArgumentException.class, () -> emitter.emit("admin", "   ", "target"));
    }
}
