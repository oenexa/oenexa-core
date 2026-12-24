package org.oenexa.ledger.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.ledger.service.LedgerHashChainVerifier.ChainVerificationResult;
import org.oenexa.ledger.service.LedgerHashChainVerifier.HashableLedgerRecord;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("LedgerHashChainVerifier SHA3-256 BDD Test Suite")
class LedgerHashChainVerifierTest {

    @Test
    @DisplayName("Given sequential double-entry ledger records, When hash-chained and verified, Then succeeds and detects any mid-chain tampering")
    void givenSequentialLedgerRecords_whenVerified_thenDetectsTampering() {
        // Given
        LedgerHashChainVerifier verifier = new LedgerHashChainVerifier();

        HashableLedgerRecord raw1 = new HashableLedgerRecord("jrn-1", "USER:1:AVAIL", "DEBIT", "USDT", new BigDecimal("100.00"), null);
        String h1 = verifier.computeEntryHash(null, raw1);
        HashableLedgerRecord r1 = new HashableLedgerRecord("jrn-1", "USER:1:AVAIL", "DEBIT", "USDT", new BigDecimal("100.00"), h1);

        HashableLedgerRecord raw2 = new HashableLedgerRecord("jrn-1", "USER:2:AVAIL", "CREDIT", "USDT", new BigDecimal("100.00"), null);
        String h2 = verifier.computeEntryHash(h1, raw2);
        HashableLedgerRecord r2 = new HashableLedgerRecord("jrn-1", "USER:2:AVAIL", "CREDIT", "USDT", new BigDecimal("100.00"), h2);

        // When: verify intact chain
        ChainVerificationResult intact = verifier.verifyChain(List.of(r1, r2));

        // Then
        assertTrue(intact.valid());
        assertEquals(2, intact.verifiedCount());
        assertEquals(h2, intact.terminalHash());
        assertEquals(-1, intact.brokenAtIndex());

        // When: tamper amount on second record
        HashableLedgerRecord tamperedR2 = new HashableLedgerRecord("jrn-1", "USER:2:AVAIL", "CREDIT", "USDT", new BigDecimal("999.00"), h2);
        ChainVerificationResult broken = verifier.verifyChain(List.of(r1, tamperedR2));

        // Then
        assertFalse(broken.valid());
        assertEquals(1, broken.brokenAtIndex());
        assertEquals(h1, broken.terminalHash());
    }

    @Test
    @DisplayName("Given empty, null, or missing-hash records, When verified, Then handles edge cases cleanly")
    void givenEdgeCases_whenVerified_thenHandlesSafely() {
        // Given
        LedgerHashChainVerifier verifier = new LedgerHashChainVerifier();

        // When / Then
        assertTrue(verifier.verifyChain(null).valid());
        assertTrue(verifier.verifyChain(List.of()).valid());
        assertEquals(LedgerHashChainVerifier.GENESIS_HASH, verifier.verifyChain(List.of()).terminalHash());
        assertThrows(IllegalArgumentException.class, () -> verifier.computeEntryHash(null, null));

        HashableLedgerRecord nullHash = new HashableLedgerRecord(null, null, null, null, null, null);
        assertFalse(verifier.verifyChain(List.of(nullHash)).valid());
    }
}
