package org.oenexa.wallet.service;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.security.pqc.PqcWalletAddressVerifier;
import org.oenexa.security.pqc.PqcWalletBindingChallengeService;
import org.oenexa.security.pqc.PqcWalletBindingChallengeService.ChallengeStore;
import org.oenexa.security.pqc.PqcWalletBindingChallengeService.WalletBindingChallenge;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.DriverManager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class JpaPqcChallengeStoreTest {
    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05.987654321Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final Duration TTL = Duration.ofMinutes(5);
    private static final String KEY = "0x" + "cd".repeat(PqcWalletAddressVerifier.ML_DSA_65_PUBLIC_KEY_BYTES);
    private static final String ADDRESS = PqcWalletAddressVerifier.deriveCanonicalAddress(KEY);
    private static final String OWNER = UUID.randomUUID().toString();

    @Autowired private ChallengeStore store;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactions;

    private PqcWalletBindingChallengeService replica() {
        return new PqcWalletBindingChallengeService(CLOCK, TTL, store);
    }

    private WalletBindingChallenge issue() {
        return replica().issueChallenge(OWNER, KEY, ADDRESS, PqcWalletAddressVerifier.ML_DSA_65,
                PqcWalletAddressVerifier.BINDING_VERSION_V1);
    }

    @Test
    @DisplayName("Given an issued challenge, When reloaded and consumed, Then its exact signed fields and expiry boundaries survive storage")
    void preservesMessageAndTimeBounds() {
        // Given
        var challenge = issue();
        String id = challenge.challengeId();

        // When
        var persisted = store.find(id);

        // Then
        assertEquals(challenge, persisted);
        assertNull(store.find("missing"));
        assertFalse(store.consume("missing", NOW));
        assertFalse(store.consume(id, challenge.issuedAt().minusMillis(1)));
        assertFalse(store.consume(id, challenge.expiresAt()));
        assertTrue(store.consume(id, challenge.expiresAt().minusMillis(1)));
        assertThrows(DataIntegrityViolationException.class, () -> store.put(challenge));
        assertFalse(store.consume(id, NOW));
    }

    @Test
    @DisplayName("Given two wallet replicas, When both redeem the same challenge concurrently, Then only one reaches signature verification")
    void concurrentRedemptionHasOneWinner() throws Exception {
        // Given
        var challenge = issue();
        var first = replica();
        var second = replica();
        var barrier = new CyclicBarrier(2);
        var attempts = new AtomicInteger();

        // When
        try (var workers = Executors.newVirtualThreadPerTaskExecutor()) {
            var one = workers.submit(() -> redeem(first, challenge, attempts, barrier));
            var two = workers.submit(() -> redeem(second, challenge, attempts, barrier));

            // Then
            assertNotEquals(one.get(15, TimeUnit.SECONDS), two.get(15, TimeUnit.SECONDS));
            assertEquals(1, attempts.get());
        }
    }

    private static boolean redeem(PqcWalletBindingChallengeService service, WalletBindingChallenge challenge,
                                  AtomicInteger attempts, CyclicBarrier barrier) throws Exception {
        barrier.await(10, TimeUnit.SECONDS);
        try {
            service.verifyAndConsumeChallenge(challenge.challengeId(), OWNER, "proof", (key, message, signature) -> {
                attempts.incrementAndGet();
                return key.equals(KEY) && message.equals(challenge.challengeMessage()) && signature.equals("proof");
            });
            return true;
        } catch (IllegalStateException replay) {
            assertTrue(replay.getMessage().contains("replay"));
            return false;
        }
    }

    @Test
    @DisplayName("Given an invalid proof, When its binding transaction rolls back, Then another replica still sees the recorded consumption")
    void failedVerificationCannotReopenChallenge() {
        // Given
        var challenge = issue();
        String id = challenge.challengeId();
        var transaction = new TransactionTemplate(transactions);

        // When
        assertThrows(SecurityException.class, () -> transaction.executeWithoutResult(status ->
                replica().verifyAndConsumeChallenge(id, OWNER, "invalid", (key, message, proof) -> false)));

        // Then
        assertEquals(NOW.toEpochMilli(), jdbc.queryForObject(
                "select consumed_at_ms from pqc_wallet_challenges where challenge_id = ?", Long.class, id));
        assertThrows(IllegalStateException.class, () -> replica().verifyAndConsumeChallenge(
                id, OWNER, "retry", (key, message, proof) -> fail("Replayed proof reached verification")));
    }

    @Test
    @DisplayName("Given a MySQL-compatible H2 database, When Flyway applies the wallet migrations, Then bindings and challenges coexist with valid checksums")
    void appliesBindingAndChallengeMigrations() throws Exception {
        // Given
        String url = "jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE";
        try (var connection = DriverManager.getConnection(url)) {
            var flyway = Flyway.configure().dataSource(url, "", "").target("3").load();

            // When
            var migrated = flyway.migrate();

            // Then
            assertEquals(3, migrated.migrationsExecuted);
            flyway.validate();
            try (var statement = connection.createStatement();
                 var rows = statement.executeQuery("""
                         select b.public_key_fingerprint, c.nonce_hex, c.issued_at_ms, c.expires_at_ms, c.consumed_at_ms
                         from pqc_wallet_bindings b join pqc_wallet_challenges c on c.challenge_id = b.challenge_id
                         """)) {
                assertFalse(rows.next());
            }
        }
    }
}
