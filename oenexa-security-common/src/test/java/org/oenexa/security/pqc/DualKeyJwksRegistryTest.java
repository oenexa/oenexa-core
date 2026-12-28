package org.oenexa.security.pqc;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.security.pqc.DualKeyJwksRegistry.KeyStatus;
import org.oenexa.security.pqc.DualKeyJwksRegistry.SigningAlgorithm;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("DualKeyJwksRegistry: RS256 + Versioned ML-DSA-65 JWKS Metadata")
class DualKeyJwksRegistryTest {

    @Test
    @DisplayName("Given RS256 and ML-DSA-65 keys, when exported as JWKS, then both classical and PQC descriptors appear and revoked/expired keys are excluded")
    void givenDualKeys_whenExportingJwks_thenIncludesActiveAndGraceAndExcludesRevokedOrExpired() {
        DualKeyJwksRegistry registry = new DualKeyJwksRegistry();
        Instant now = Instant.now();

        registry.registerKey("rsa-v1", 1, SigningAlgorithm.RS256,
                "rsa-pub-bytes".getBytes(StandardCharsets.UTF_8), now.plusSeconds(3600));
        registry.registerKey("mldsa-v2", 2, SigningAlgorithm.ML_DSA_65,
                "mldsa-pub-bytes".getBytes(StandardCharsets.UTF_8), null);
        registry.registerKey("expired-v1", 1, SigningAlgorithm.ML_DSA_65,
                "old-pub".getBytes(StandardCharsets.UTF_8), now.minusSeconds(10));

        // Transition rsa-v1 to grace verify-only (still verifiable)
        registry.transitionKeyStatus("rsa-v1", KeyStatus.GRACE_VERIFY_ONLY);

        assertTrue(registry.findVerifiableKey("rsa-v1", now).isPresent());
        assertTrue(registry.findVerifiableKey("mldsa-v2", now).isPresent());
        assertTrue(registry.findVerifiableKey("expired-v1", now).isEmpty());

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> keys = (List<Map<String, Object>>) registry.exportJwksDocument(now).get("keys");
        assertEquals(2, keys.size());
        assertTrue(keys.stream().anyMatch(k -> "RS256".equals(k.get("alg"))));
        assertTrue(keys.stream().anyMatch(k -> "ML-DSA-65".equals(k.get("alg"))
                && "FIPS-204-ML-DSA-65".equals(k.get("pqc_suite"))));

        // Revoking rsa-v1 immediately excludes it from verification and JWKS export
        registry.transitionKeyStatus("rsa-v1", KeyStatus.REVOKED);
        assertTrue(registry.findVerifiableKey("rsa-v1", now).isEmpty());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> afterRevoke = (List<Map<String, Object>>) registry.exportJwksDocument(now).get("keys");
        assertEquals(1, afterRevoke.size());
    }

    @Test
    @DisplayName("Given invalid registration or unknown kid, when called, then IllegalArgumentException is thrown")
    void givenInvalidArguments_whenCalled_thenThrowsIllegalArgumentException() {
        // Given
        DualKeyJwksRegistry registry = new DualKeyJwksRegistry();
        // When
        assertThrows(IllegalArgumentException.class,
                () -> registry.registerKey(null, 1, SigningAlgorithm.ML_DSA_65, new byte[]{1}, null));
        assertThrows(IllegalArgumentException.class,
                () -> registry.registerKey("k1", 1, null, new byte[]{1}, null));
        assertThrows(IllegalArgumentException.class,
                () -> registry.registerKey("k1", 1, SigningAlgorithm.ML_DSA_65, null, null));
        assertThrows(IllegalArgumentException.class,
                () -> registry.registerKey(" ", 1, SigningAlgorithm.RS256, new byte[]{1}, null));
        assertThrows(IllegalArgumentException.class,
                () -> registry.registerKey("k1", 0, SigningAlgorithm.RS256, new byte[]{1}, null));
        assertThrows(IllegalArgumentException.class,
                () -> registry.registerKey("k1", 1, SigningAlgorithm.ML_DSA_65, new byte[0], null));
        assertThrows(IllegalArgumentException.class,
                () -> registry.transitionKeyStatus("non-existent", KeyStatus.REVOKED));
        // Then
        assertTrue(registry.findVerifiableKey("k1", Instant.now()).isEmpty());
    }
}
