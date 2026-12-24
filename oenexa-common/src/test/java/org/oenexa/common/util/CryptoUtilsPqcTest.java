package org.oenexa.common.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("CryptoUtils Post-Quantum SHA3-256 & HKDF-SHA3-256 BDD Test Suite")
class CryptoUtilsPqcTest {

    @Test
    @DisplayName("Given plaintext input, When computing SHA3-256 and HKDF-SHA3-256, Then produces deterministic quantum-safe outputs")
    void givenInput_whenComputingSha3AndHkdf_thenDeterministicAndDistinct() {
        // Given
        String h1 = CryptoUtils.sha3_256("oenexa-pqc-ledger");
        String h2 = CryptoUtils.sha3_256("oenexa-pqc-ledger");
        String h3 = CryptoUtils.sha3_256("oenexa-pqc-ledger-tampered");

        // Then
        assertEquals(64, h1.length());
        assertEquals(h1, h2);
        assertNotEquals(h1, h3);

        // HKDF-SHA3-256 multi-block derivation (64 bytes = 2 blocks)
        byte[] ikm = "shared-mlkem768-secret".getBytes(StandardCharsets.UTF_8);
        byte[] salt = "session-salt".getBytes(StandardCharsets.UTF_8);
        byte[] info = "OENEXA_KEY_V1".getBytes(StandardCharsets.UTF_8);
        byte[] derived1 = CryptoUtils.hkdfSha3_256(ikm, salt, info, 64);
        byte[] derived2 = CryptoUtils.hkdfSha3_256(ikm, salt, info, 64);
        byte[] derivedDefaultSalt = CryptoUtils.hkdfSha3_256(ikm, null, null, 32);

        assertEquals(64, derived1.length);
        assertArrayEquals(derived1, derived2);
        assertEquals(32, derivedDefaultSalt.length);
    }

    @Test
    @DisplayName("Given invalid HKDF inputs or unsupported HMAC algorithm, When invoked, Then fails closed")
    void givenInvalidInputs_whenInvoked_thenThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> CryptoUtils.hkdfSha3_256(null, null, null, 32));
        assertThrows(IllegalArgumentException.class, () -> CryptoUtils.hkdfSha3_256(new byte[0], null, null, 32));
        assertThrows(IllegalArgumentException.class, () -> CryptoUtils.hkdfSha3_256(new byte[]{1}, null, null, 0));
        assertThrows(IllegalArgumentException.class, () -> CryptoUtils.hkdfSha3_256(new byte[]{1}, null, null, 9000));
        assertThrows(IllegalStateException.class, () -> CryptoUtils.hmacRaw(new byte[]{1}, new byte[]{1}, "NO_SUCH_MAC"));
    }
}
