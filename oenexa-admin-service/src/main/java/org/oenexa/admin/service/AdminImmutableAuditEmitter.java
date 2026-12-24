package org.oenexa.admin.service;

import org.oenexa.common.util.CryptoUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Emits tamper-evident, SHA3-256 hash-chained immutable audit events for every admin operation
 * in {@code oenexa-admin-service}.
 */
@Service
public class AdminImmutableAuditEmitter {

    public static final String GENESIS_HASH = "0".repeat(64);
    private static final Logger log = LoggerFactory.getLogger(AdminImmutableAuditEmitter.class);

    public record ImmutableAdminAuditEvent(
            String eventId,
            String actor,
            String action,
            String target,
            String previousHash,
            String eventHash,
            Instant occurredAt
    ) {}

    private final List<ImmutableAdminAuditEvent> events = new CopyOnWriteArrayList<>();
    private final AtomicReference<String> lastHash = new AtomicReference<>(GENESIS_HASH);

    public synchronized ImmutableAdminAuditEvent emit(String actor, String action, String target) {
        if (actor == null || actor.isBlank() || action == null || action.isBlank()) {
            throw new IllegalArgumentException("actor and action are required");
        }
        String safeTarget = target == null ? "" : target.trim();
        String eventId = UUID.randomUUID().toString();
        Instant now = Instant.now();
        String prev = lastHash.get();
        String hash = computeHash(eventId, actor.trim(), action.trim(), safeTarget, prev, now);

        ImmutableAdminAuditEvent event = new ImmutableAdminAuditEvent(
                eventId, actor.trim(), action.trim(), safeTarget, prev, hash, now
        );
        events.add(event);
        lastHash.set(hash);
        log.info("Admin audit event emitted: eventId={}, actor={}, action={}, target={}, hash={}",
                eventId, event.actor(), event.action(), safeTarget, hash);
        return event;
    }

    public List<ImmutableAdminAuditEvent> getAuditLog() {
        return List.copyOf(events);
    }

    public boolean verifyChainIntegrity() {
        return verifyChain(events);
    }

    public static boolean verifyChain(List<ImmutableAdminAuditEvent> chain) {
        String expectedPrev = GENESIS_HASH;
        for (ImmutableAdminAuditEvent e : chain) {
            if (!expectedPrev.equals(e.previousHash())) {
                return false;
            }
            String recomputed = computeHash(
                    e.eventId(), e.actor(), e.action(), e.target(), e.previousHash(), e.occurredAt());
            if (!recomputed.equals(e.eventHash())) {
                return false;
            }
            expectedPrev = e.eventHash();
        }
        return true;
    }

    static String computeHash(
            String eventId,
            String actor,
            String action,
            String target,
            String previousHash,
            Instant occurredAt
    ) {
        String canonical = eventId + "|" + actor + "|" + action + "|" + target + "|" + previousHash + "|" + occurredAt;
        return CryptoUtils.sha3_256(canonical);
    }
}
