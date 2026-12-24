package org.oenexa.securitysvc.service.impl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.securitysvc.service.impl.PqcVaultEnvelopeService.WrappedSecret;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase PQC-3 PqcVaultEnvelopeService BDD Test Suite")
class PqcVaultEnvelopeServiceTest {

    @Test
    @DisplayName("Given ML-KEM-768 vault service, When wrapping secret and rotating master KEK, Then old and new secrets both unwrap cleanly and tampered AAD fails")
    void givenMasterKekRotation_whenWrappingAndUnwrapping_thenPreservesDecryptabilityAndIntegrity() {
        // Given
        PqcVaultEnvelopeService vault = new PqcVaultEnvelopeService();
        String v1 = vault.getActiveKeyVersionId();

        // When: wrap secret under v1, then rotate to v2, then wrap another secret under v2
        WrappedSecret wrappedV1 = vault.wrapSecret("dek-tenant-001", "tenant:001");
        String v2 = vault.rotateMasterKemKeyPair();
        WrappedSecret wrappedV2 = vault.wrapSecret("dek-tenant-002", "tenant:002");

        // Then
        assertNotEquals(v1, v2);
        assertEquals(2, vault.getKeyVersionCount());
        assertEquals("ML-KEM-768+AES-256-GCM", wrappedV1.algorithm());
        assertEquals("dek-tenant-001", vault.unwrapSecret(wrappedV1, "tenant:001"));
        assertEquals("dek-tenant-002", vault.unwrapSecret(wrappedV2, "tenant:002"));

        // Tampered AAD must fail closed
        assertThrows(SecurityException.class, () -> vault.unwrapSecret(wrappedV1, "tenant:999"));
    }

    @Test
    @DisplayName("Given invalid plaintext or unknown key version, When wrap/unwrap called, Then throws IllegalArgumentException")
    void givenInvalidInputs_whenCalled_thenThrowsIllegalArgument() {
        // Given
        PqcVaultEnvelopeService vault = new PqcVaultEnvelopeService();

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> vault.wrapSecret("", "aad"));
        assertThrows(IllegalArgumentException.class, () -> vault.wrapSecret(null, "aad"));
        assertThrows(IllegalArgumentException.class, () -> vault.unwrapSecret(null, "aad"));
        assertThrows(IllegalArgumentException.class, () -> vault.unwrapSecret(
                new WrappedSecret("mlkem768_missing", "ML-KEM-768+AES-256-GCM", "00", "00", "00", java.time.Instant.now()), "aad"
        ));
    }
}
