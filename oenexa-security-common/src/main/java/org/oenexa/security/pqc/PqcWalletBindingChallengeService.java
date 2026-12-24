package org.oenexa.security.pqc;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.Set;

/**
 * Single-use, expiry-bound PQC wallet binding challenge and proof-of-possession coordinator.
 *
 * <p>Enforces canonical raw-public-key-to-address validation via {@link PqcWalletAddressVerifier},
 * binds every challenge to an explicit owner user ID and expiry timestamp, prevents replay by
 * atomically consuming challenges on verification, and delegates ML-DSA-65 signature verification
 * to a {@link PqcSignatureVerifier} adapter. Production replicas must share a store.</p>
 */
public class PqcWalletBindingChallengeService {

    public static final String DOMAIN_PREFIX = "OENEXA:WALLET_BINDING:v1";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();

    @FunctionalInterface
    public interface PqcSignatureVerifier {
        boolean verify(String publicKeyHex, String domainSeparatedMessage, String signatureHex);
    }

    /** Consume must be atomic, durable, and independent of any subsequent binding transaction. */
    public interface ChallengeStore {
        void put(WalletBindingChallenge challenge);
        WalletBindingChallenge find(String challengeId);
        boolean consume(String challengeId, Instant now);
    }

    public record WalletBindingChallenge(
            String challengeId,
            String ownerUserId,
            String publicKeyHex,
            String canonicalAddress,
            String algorithm,
            String bindingVersion,
            String nonceHex,
            String challengeMessage,
            Instant issuedAt,
            Instant expiresAt
    ) {}

    public record VerifiedWalletBinding(
            String challengeId,
            String ownerUserId,
            String canonicalAddress,
            String publicKeyHex,
            String publicKeyFingerprint,
            String algorithm,
            String bindingVersion,
            Instant verifiedAt,
            Instant expiresAt
    ) {}

    private final Clock clock;
    private final Duration challengeTtl;
    private final ChallengeStore challenges;

    public PqcWalletBindingChallengeService() {
        this(Clock.systemUTC(), Duration.ofMinutes(5));
    }

    public PqcWalletBindingChallengeService(Clock clock, Duration challengeTtl) {
        this(clock, challengeTtl, new LocalChallengeStore());
    }

    public PqcWalletBindingChallengeService(Clock clock, Duration challengeTtl, ChallengeStore store) {
        this.clock = Objects.requireNonNull(clock, "clock is required");
        this.challenges = Objects.requireNonNull(store, "challenge store is required");
        if (challengeTtl == null || challengeTtl.compareTo(Duration.ofMillis(1)) < 0) {
            throw new IllegalArgumentException("challengeTtl must be at least one millisecond");
        }
        this.challengeTtl = challengeTtl.truncatedTo(ChronoUnit.MILLIS);
    }

    public static String messageFor(String owner, String address, String nonceHex, Instant expiresAt) {
        return DOMAIN_PREFIX + ":" + owner + ":" + address + ":" + nonceHex + ":" + expiresAt.toEpochMilli();
    }

    public WalletBindingChallenge issueChallenge(
            String ownerUserId,
            String publicKeyHex,
            String claimedAddress,
            String algorithm,
            String bindingVersion
    ) {
        if (ownerUserId == null || ownerUserId.isBlank()) {
            throw new IllegalArgumentException("ownerUserId is required");
        }
        PqcWalletAddressVerifier.verifyAddressBinding(publicKeyHex, claimedAddress, algorithm, bindingVersion);

        String normalizedOwner = ownerUserId.trim();
        byte[] nonceBytes = new byte[32];
        SECURE_RANDOM.nextBytes(nonceBytes);
        String nonceHex = HEX.formatHex(nonceBytes);

        Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
        Instant expiresAt = now.plus(challengeTtl);
        String challengeId = "pqc_ch_" + UUID.randomUUID().toString().replace("-", "");
        String message = messageFor(normalizedOwner, claimedAddress, nonceHex, expiresAt);

        WalletBindingChallenge challenge = new WalletBindingChallenge(
                challengeId,
                normalizedOwner,
                publicKeyHex,
                claimedAddress,
                algorithm,
                bindingVersion,
                nonceHex,
                message,
                now,
                expiresAt
        );
        challenges.put(challenge);
        return challenge;
    }

    public VerifiedWalletBinding verifyAndConsumeChallenge(
            String challengeId,
            String ownerUserId,
            String signatureHex,
            PqcSignatureVerifier signatureVerifier
    ) {
        if (challengeId == null || challengeId.isBlank()) {
            throw new IllegalArgumentException("challengeId is required");
        }
        if (ownerUserId == null || ownerUserId.isBlank()) {
            throw new IllegalArgumentException("ownerUserId is required");
        }
        if (signatureHex == null || signatureHex.isBlank()) {
            throw new IllegalArgumentException("signatureHex is required");
        }
        if (signatureVerifier == null) {
            throw new IllegalArgumentException("signatureVerifier is required");
        }

        WalletBindingChallenge ch = challenges.find(challengeId.trim());
        if (ch == null) {
            throw new IllegalArgumentException("Wallet binding challenge not found");
        }
        if (!ch.ownerUserId().equals(ownerUserId.trim())) {
            throw new SecurityException("Challenge owner mismatch");
        }
        Instant now = clock.instant();
        requireNotExpired(ch.expiresAt(), now);
        if (!challenges.consume(ch.challengeId(), now)) {
            throw new IllegalStateException("Wallet binding challenge has already been consumed (replay rejected)");
        }
        PqcWalletAddressVerifier.verifyAddressBinding(ch.publicKeyHex(), ch.canonicalAddress(), ch.algorithm(), ch.bindingVersion());
        boolean valid = signatureVerifier.verify(ch.publicKeyHex(), ch.challengeMessage(), signatureHex);
        if (!valid) {
            throw new SecurityException("ML-DSA-65 proof-of-possession signature verification failed");
        }

        Instant verifiedAt = clock.instant();
        requireNotExpired(ch.expiresAt(), verifiedAt);
        // The native address already contains SHA3-256 of the raw key, independent of its text prefix.
        String fingerprint = ch.canonicalAddress().substring(2);

        return new VerifiedWalletBinding(
                ch.challengeId(),
                ch.ownerUserId(),
                ch.canonicalAddress(),
                ch.publicKeyHex(),
                fingerprint,
                ch.algorithm(),
                ch.bindingVersion(),
                verifiedAt,
                ch.expiresAt()
        );
    }

    /** Recheck after the external approval request and before saving a binding. */
    public void requireFresh(VerifiedWalletBinding proof) {
        requireNotExpired(proof.expiresAt(), clock.instant());
    }

    private static void requireNotExpired(Instant expiresAt, Instant now) {
        if (!now.isBefore(expiresAt)) {
            throw new IllegalStateException("Wallet binding challenge has expired");
        }
    }

    /** Isolated single-process use. The wallet application injects its database-backed store. */
    static final class LocalChallengeStore implements ChallengeStore {
        private final Map<String, WalletBindingChallenge> entries = new HashMap<>();
        private final Set<String> consumed = new HashSet<>();

        @Override
        public synchronized void put(WalletBindingChallenge challenge) {
            entries.values().removeIf(previous -> !previous.expiresAt().isAfter(challenge.issuedAt()));
            consumed.retainAll(entries.keySet());
            entries.put(challenge.challengeId(), challenge);
        }

        @Override
        public synchronized WalletBindingChallenge find(String challengeId) {
            return entries.get(challengeId);
        }

        @Override
        public synchronized boolean consume(String challengeId, Instant now) {
            return entries.containsKey(challengeId) && consumed.add(challengeId);
        }
    }
}
