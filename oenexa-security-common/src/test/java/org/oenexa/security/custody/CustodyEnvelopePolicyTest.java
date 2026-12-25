package org.oenexa.security.custody;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.oenexa.security.custody.CustodyKeyVaultSpi.SealedSeedEnvelope;
import org.oenexa.security.custody.CustodyKeyVaultSpi.ZeroizableSeed;
import org.oenexa.security.pqc.MlKem768EnvelopeCipher;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class CustodyEnvelopePolicyTest {
    private static final String KEY = "test-vault";
    private final MlKemCustodyKeyVault vault = new MlKemCustodyKeyVault();

    @ParameterizedTest
    @ValueSource(strings = {"provider", "blank-provider", "missing-provider", "algorithm", "key",
            "missing-key", "empty", "missing", "malformed"})
    @DisplayName("Given altered envelope metadata or content, When custody opens the envelope, Then no seed is returned")
    void rejectsMismatchedMetadata(String alteration) {
        // Given
        vault.registerKey(KEY);
        var original = vault.sealMasterSeed(KEY, new byte[32]);
        var altered = new SealedSeedEnvelope(
                switch (alteration) {
                    case "key" -> "unregistered";
                    case "missing-key" -> null;
                    default -> KEY;
                }, original.keyVersion(),
                switch (alteration) {
                    case "provider" -> "unknown";
                    case "blank-provider" -> " ";
                    case "missing-provider" -> null;
                    default -> original.provider();
                },
                alteration.equals("algorithm") ? "unknown" : original.algorithm(),
                switch (alteration) {
                    case "empty" -> new byte[0];
                    case "missing" -> null;
                    case "malformed" -> new byte[1];
                    default -> original.ciphertext();
                }, original.sealedAt());

        // When
        assertThrows(SecurityException.class, () -> {
            try (var ignored = vault.unsealMasterSeed(altered)) {
                fail("An altered envelope was accepted");
            }
        });

        // Then the genuine envelope remains usable
        try (var seed = vault.unsealMasterSeed(original)) {
            assertEquals(32, seed.seedView().length);
        }
    }

    @Test
    @DisplayName("Given a wrapping provider without a usable label or payload, When sealing, Then custody never returns an unusable envelope")
    void requiresUsableWrappingOutput() {
        // Given
        record BrokenHook(String providerName, byte[] result) implements MlKemCustodyKeyVault.HsmKeyWrappingHook {
            public byte[] wrap(String keyId, byte[] payload) { return result; }
            public byte[] unwrap(String keyId, byte[] payload) { throw new AssertionError("Unexpected unwrap"); }
        }
        for (var hook : new BrokenHook[]{new BrokenHook(null, new byte[1]), new BrokenHook(" ", new byte[1]),
                new BrokenHook("test", null), new BrokenHook("test", new byte[0])}) {
            var broken = new MlKemCustodyKeyVault(hook);
            broken.registerKey(KEY);

            // When
            var error = assertThrows(SecurityException.class, () -> broken.sealMasterSeed(KEY, new byte[32]));

            // Then
            assertEquals("Custody wrapping unavailable", error.getMessage());
        }
    }

    @Test
    @DisplayName("Given an in-memory key rotation, When unsealing, Then the previous version is rejected and the active version opens")
    void checksKeyVersionAndClearsSeed() {
        // Given
        assertEquals(1, vault.registerKey(KEY));
        var old = vault.sealMasterSeed(KEY, new byte[16]);

        // When
        assertEquals(2, vault.registerKey(KEY));
        assertThrows(SecurityException.class, () -> vault.unsealMasterSeed(old));
        byte[] input = new byte[64];
        Arrays.fill(input, (byte) 1);
        var current = vault.sealMasterSeed(KEY, input);
        var seed = vault.unsealMasterSeed(current);
        byte[] view;
        try (seed) {
            view = seed.seedView();
            assertTrue(Arrays.equals(input, view));
        }

        // Then
        assertTrue(seed.isClosed());
        assertTrue(Arrays.equals(new byte[64], view));
        assertThrows(IllegalStateException.class, seed::seedView);
    }

    @Test
    @DisplayName("Given missing keys and invalid seed lengths, When custody validates input, Then every operation fails closed")
    void rejectsInvalidInputs() {
        // Given
        vault.registerKey(KEY);

        // When
        assertThrows(IllegalArgumentException.class, () -> vault.registerKey(null));
        assertThrows(IllegalArgumentException.class, () -> vault.registerKey(" "));
        assertThrows(SecurityException.class, () -> vault.unsealMasterSeed(null));
        assertThrows(SecurityException.class, () -> vault.sealMasterSeed(null, new byte[32]));
        assertThrows(SecurityException.class, () -> vault.sealMasterSeed("unknown", new byte[32]));
        for (byte[] input : new byte[][]{null, new byte[15], new byte[65]}) {
            assertThrows(IllegalArgumentException.class, () -> vault.sealMasterSeed(KEY, input));
            assertThrows(IllegalArgumentException.class, () -> new ZeroizableSeed(input));
        }

        // Then
        assertEquals(1, vault.sealMasterSeed(KEY, new byte[32]).keyVersion());
    }

    @Test
    @DisplayName("Given the HD seed API, When sealing without a context, Then only valid seed lengths can round trip")
    void checksHdSeedLengths() {
        // Given
        var recipient = MlKem768EnvelopeCipher.generateKeyPair();
        byte[] input = new byte[32];

        // When
        var envelope = Bip32HdKeyEngine.sealMasterSeed(recipient.getPublic(), input, null);
        var opened = Bip32HdKeyEngine.unsealMasterSeed(recipient.getPrivate(), envelope, null);

        // Then
        assertTrue(Arrays.equals(input, opened));
        for (byte[] invalid : new byte[][]{null, new byte[15], new byte[65]}) {
            assertThrows(IllegalArgumentException.class,
                    () -> Bip32HdKeyEngine.sealMasterSeed(recipient.getPublic(), invalid, null));
            assertThrows(IllegalArgumentException.class,
                    () -> new Bip32HdKeyEngine.ExtendedPrivateKey(input, invalid, 0, 0));
            assertThrows(IllegalArgumentException.class,
                    () -> new Bip32HdKeyEngine.ExtendedPrivateKey(invalid, input, 0, 0));
        }
    }
}
