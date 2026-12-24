package org.oenexa.wallet.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.security.pqc.PqcWalletAddressVerifier;
import org.oenexa.security.pqc.PqcWalletBindingChallengeService;
import org.oenexa.wallet.repository.PqcWalletBindingRepository;
import org.oenexa.wallet.service.PqcWalletBindingService.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class PqcWalletBindingServiceTest {
    private static final String KEY = "cd".repeat(PqcWalletAddressVerifier.ML_DSA_65_PUBLIC_KEY_BYTES);
    private static final String ADDRESS = PqcWalletAddressVerifier.deriveCanonicalAddress(KEY);
    private static final String OWNER = "user-pqc-1";
    private static final IssueBindingChallengeRequest REQUEST =
            new IssueBindingChallengeRequest(OWNER, KEY, ADDRESS, null, null);

    @Autowired
    private PqcWalletBindingRepository repository;

    private PqcWalletBindingService service() {
        return new PqcWalletBindingService(repository, new PqcWalletBindingChallengeService(),
                (key, message, proof) -> key.equals(KEY) && proof.equals("accepted"),
                (owner, address) -> {
                    assertEquals(OWNER, owner);
                    assertEquals(ADDRESS, address);
                    return "EVAL-" + java.util.UUID.randomUUID();
                });
    }

    @Test
    @DisplayName("Given an issued challenge, When a caller supplies a different public key or invalid proof, Then no binding is stored")
    void rejectsSubstitution() {
        // Given
        var service = service();
        var challenge = service.issueChallenge(REQUEST);
        var other = service.issueChallenge(REQUEST);
        String different = "ef".repeat(PqcWalletAddressVerifier.ML_DSA_65_PUBLIC_KEY_BYTES);

        // When
        assertThrows(SecurityException.class, () -> service.verifyAndPersistBinding(
                new VerifyBindingRequest(challenge.challengeId(), OWNER, different, "accepted")));
        assertThrows(SecurityException.class, () -> service.verifyAndPersistBinding(
                new VerifyBindingRequest(other.challengeId(), OWNER, KEY, "rejected")));

        // Then
        assertFalse(service.isVerifiedNativeBinding(ADDRESS));
        assertTrue(service.getUserBindings(OWNER).isEmpty());
    }

    @Test
    @DisplayName("Given a verified proof, When the caller omits its duplicate key, Then the original key is persisted once")
    void persistsOnlyChallengedKey() {
        // Given
        var service = service();
        var challenge = service.issueChallenge(REQUEST);
        var concurrent = service.issueChallenge(new IssueBindingChallengeRequest(OWNER, KEY, ADDRESS, "ML-DSA-65", "v1"));

        // When
        var response = service.verifyAndPersistBinding(new VerifyBindingRequest(challenge.challengeId(), OWNER, null, "accepted"));

        // Then
        assertEquals(ADDRESS.substring(2), response.publicKeyFingerprint());
        assertEquals(KEY, repository.findById(response.id()).orElseThrow().getPublicKeyHex());
        assertEquals(1, service.getUserBindings(OWNER).size());
        assertTrue(service.isVerifiedNativeBinding(ADDRESS));
        assertFalse(service.isVerifiedNativeBinding("not-canonical"));
        assertThrows(IllegalStateException.class, () -> service.issueChallenge(REQUEST));
        assertThrows(IllegalStateException.class, () -> service.verifyAndPersistBinding(
                new VerifyBindingRequest(concurrent.challengeId(), OWNER, "0x" + KEY, "accepted")));
    }

    @Test
    @DisplayName("Given incomplete requests, When binding methods are called, Then invalid fields are rejected")
    void rejectsMissingFields() {
        // Given
        var service = service();

        // When
        var invalid = new IssueBindingChallengeRequest(OWNER, KEY, null, " ", " ");

        // Then
        assertThrows(IllegalArgumentException.class, () -> service.issueChallenge(null));
        assertThrows(IllegalArgumentException.class, () -> service.issueChallenge(invalid));
        assertThrows(IllegalArgumentException.class, () -> service.verifyAndPersistBinding(null));
        assertThrows(IllegalArgumentException.class, () -> service.getUserBindings(null));
        assertThrows(IllegalArgumentException.class, () -> service.getUserBindings(" "));
    }
}
