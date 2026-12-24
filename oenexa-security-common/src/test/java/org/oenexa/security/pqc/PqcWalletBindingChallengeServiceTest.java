package org.oenexa.security.pqc;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.security.pqc.PqcWalletBindingChallengeService.VerifiedWalletBinding;
import org.oenexa.security.pqc.PqcWalletBindingChallengeService.WalletBindingChallenge;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PqcWalletBindingChallengeService BDD Test Suite")
class PqcWalletBindingChallengeServiceTest {

    private static final String VALID_PUBKEY_HEX = "ab".repeat(PqcWalletAddressVerifier.ML_DSA_65_PUBLIC_KEY_BYTES);

    @Test
    @DisplayName("Given valid ML-DSA-65 key and address, When challenge issued and verified once, Then succeeds and rejects replay")
    void givenValidKeyAndAddress_whenVerifiedOnce_thenSucceedsAndRejectsReplay() {
        // Given
        String address = PqcWalletAddressVerifier.deriveCanonicalAddress(VALID_PUBKEY_HEX);
        PqcWalletBindingChallengeService service = new PqcWalletBindingChallengeService();

        // When
        WalletBindingChallenge challenge = service.issueChallenge(
                "user-100", VALID_PUBKEY_HEX, address,
                PqcWalletAddressVerifier.ML_DSA_65, PqcWalletAddressVerifier.BINDING_VERSION_V1
        );
        VerifiedWalletBinding binding = service.verifyAndConsumeChallenge(
                challenge.challengeId(), "user-100", "deadbeef",
                (pk, msg, sig) -> pk.equals(VALID_PUBKEY_HEX) && msg.contains(address) && sig.equals("deadbeef")
        );

        // Then
        assertEquals("user-100", binding.ownerUserId());
        assertEquals(address, binding.canonicalAddress());
        assertEquals(64, binding.publicKeyFingerprint().length());
        assertEquals(address.substring(2), binding.publicKeyFingerprint());
        assertEquals(PqcWalletAddressVerifier.ML_DSA_65, binding.algorithm());

        // Replay must be rejected
        assertThrows(IllegalStateException.class, () -> service.verifyAndConsumeChallenge(
                challenge.challengeId(), "user-100", "deadbeef", (pk, msg, sig) -> true
        ));
    }

    @Test
    @DisplayName("Given issued challenge, When owner mismatches, signature fails, or challenge expires, Then rejects fail-closed")
    void givenChallenge_whenOwnerMismatchOrExpiredOrBadSignature_thenRejectsFailClosed() {
        // Given
        String address = PqcWalletAddressVerifier.deriveCanonicalAddress(VALID_PUBKEY_HEX);
        Instant t0 = Instant.parse("2026-12-23T00:00:00Z");
        final Instant[] currentTime = {t0};
        Clock mutableClock = new Clock() {
            @Override
            public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override
            public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override
            public Instant instant() { return currentTime[0]; }
        };

        PqcWalletBindingChallengeService service = new PqcWalletBindingChallengeService(mutableClock, Duration.ofSeconds(60));
        WalletBindingChallenge ch1 = service.issueChallenge(
                "owner-1", VALID_PUBKEY_HEX, address,
                PqcWalletAddressVerifier.ML_DSA_65, PqcWalletAddressVerifier.BINDING_VERSION_V1
        );

        // Owner mismatch
        assertThrows(SecurityException.class, () -> service.verifyAndConsumeChallenge(
                ch1.challengeId(), "attacker-2", "sig", (pk, msg, sig) -> true
        ));

        // Expired challenge
        currentTime[0] = t0.plusSeconds(60);
        assertThrows(IllegalStateException.class, () -> service.verifyAndConsumeChallenge(
                ch1.challengeId(), "owner-1", "sig", (pk, msg, sig) -> true
        ));

        // Invalid signature
        currentTime[0] = t0;
        WalletBindingChallenge ch2 = service.issueChallenge(
                "owner-1", VALID_PUBKEY_HEX, address,
                PqcWalletAddressVerifier.ML_DSA_65, PqcWalletAddressVerifier.BINDING_VERSION_V1
        );
        assertThrows(SecurityException.class, () -> service.verifyAndConsumeChallenge(
                ch2.challengeId(), "owner-1", "bad-sig", (pk, msg, sig) -> false
        ));
    }

    @Test
    @DisplayName("Given a challenge close to expiry, When signature verification takes too long, Then the consumed proof cannot be persisted")
    void expiryDuringVerification() {
        // Given
        var clock = new java.util.concurrent.atomic.AtomicReference<>(Instant.EPOCH);
        var service = new PqcWalletBindingChallengeService(new Clock() {
            public Instant instant() { return clock.get(); }
            public ZoneOffset getZone() { return ZoneOffset.UTC; }
            public Clock withZone(java.time.ZoneId zone) { return this; }
        }, Duration.ofSeconds(1));
        String address = PqcWalletAddressVerifier.deriveCanonicalAddress(VALID_PUBKEY_HEX);
        var challenge = service.issueChallenge("owner", VALID_PUBKEY_HEX, address, "ML-DSA-65", "v1");

        // When
        var failure = assertThrows(IllegalStateException.class, () -> service.verifyAndConsumeChallenge(
                challenge.challengeId(), "owner", "proof", (pk, msg, sig) -> {
                    clock.set(challenge.expiresAt());
                    return true;
                }));

        // Then
        assertTrue(failure.getMessage().contains("expired"));
    }

    @Test
    @DisplayName("Given a consumed challenge, When the approval expires before storage, Then the proof is no longer usable")
    void enforcesExpiryAtPersistence() {
        // Given
        var store = new PqcWalletBindingChallengeService.LocalChallengeStore();
        var service = new PqcWalletBindingChallengeService(Clock.fixed(Instant.EPOCH, ZoneOffset.UTC),
                Duration.ofSeconds(30), store);
        String address = PqcWalletAddressVerifier.deriveCanonicalAddress(VALID_PUBKEY_HEX);
        var challenge = service.issueChallenge("owner", VALID_PUBKEY_HEX, address, "ML-DSA-65", "v1");
        var proof = service.verifyAndConsumeChallenge(challenge.challengeId(), "owner", "proof", (pk, msg, sig) -> true);

        // When
        service.requireFresh(proof);
        var later = new PqcWalletBindingChallengeService(Clock.fixed(challenge.expiresAt(), ZoneOffset.UTC),
                Duration.ofSeconds(30), store);
        later.issueChallenge("owner", VALID_PUBKEY_HEX, address, "ML-DSA-65", "v1");

        // Then
        assertThrows(IllegalStateException.class, () -> later.requireFresh(proof));
        assertNull(store.find(challenge.challengeId()));
        assertFalse(store.consume(challenge.challengeId(), challenge.expiresAt()));
    }

    @Test
    @DisplayName("Given invalid arguments, When constructing, issuing or verifying a challenge, Then validation fails")
    void givenInvalidArguments_whenInvoked_thenThrowsIllegalArgument() {
        // Given / When / Then
        assertThrows(IllegalArgumentException.class, () -> new PqcWalletBindingChallengeService(Clock.systemUTC(), Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new PqcWalletBindingChallengeService(Clock.systemUTC(), Duration.ofSeconds(-1)));
        assertThrows(IllegalArgumentException.class, () -> new PqcWalletBindingChallengeService(Clock.systemUTC(), null));

        PqcWalletBindingChallengeService service = new PqcWalletBindingChallengeService();
        assertThrows(IllegalArgumentException.class, () -> service.issueChallenge(null, VALID_PUBKEY_HEX, "0x00", "ML-DSA-65", "v1"));
        assertThrows(IllegalArgumentException.class, () -> service.issueChallenge(" ", VALID_PUBKEY_HEX, "0x00", "ML-DSA-65", "v1"));
        assertThrows(IllegalArgumentException.class, () -> service.verifyAndConsumeChallenge(null, "u1", "s", (a, b, c) -> true));
        assertThrows(IllegalArgumentException.class, () -> service.verifyAndConsumeChallenge(" ", "u1", "s", (a, b, c) -> true));
        assertThrows(IllegalArgumentException.class, () -> service.verifyAndConsumeChallenge("id", null, "s", (a, b, c) -> true));
        assertThrows(IllegalArgumentException.class, () -> service.verifyAndConsumeChallenge("id", " ", "s", (a, b, c) -> true));
        assertThrows(IllegalArgumentException.class, () -> service.verifyAndConsumeChallenge("id", "u1", null, (a, b, c) -> true));
        assertThrows(IllegalArgumentException.class, () -> service.verifyAndConsumeChallenge("id", "u1", " ", (a, b, c) -> true));
        assertThrows(IllegalArgumentException.class, () -> service.verifyAndConsumeChallenge("id", "u1", "s", null));
        assertThrows(IllegalArgumentException.class, () -> service.verifyAndConsumeChallenge("missing-id", "u1", "s", (a, b, c) -> true));
    }
}
