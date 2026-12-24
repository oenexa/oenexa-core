package org.oenexa.exchange.service;

import org.oenexa.common.util.CryptoUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Live Bitget/Binance/multi-exchange circuit-breaker metrics and fail-closed kill-switch
 * with tamper-evident SHA3-256 audit logs for {@code oenexa-exchange-integration-service}.
 */
@Service
public class ExchangeCircuitBreakerAndKillSwitchService {

    private static final Logger log = LoggerFactory.getLogger(ExchangeCircuitBreakerAndKillSwitchService.class);

    public enum BreakerState {
        CLOSED, OPEN, HALF_OPEN
    }

    public record VenueCircuitMetrics(
            String venue,
            BreakerState state,
            int consecutiveFailures,
            long totalFailures,
            long totalSuccesses,
            boolean killSwitchActive,
            Instant openUntil
    ) {}

    public record KillSwitchAuditEntry(
            String auditId,
            String scope,
            String action,
            String actor,
            String reason,
            String sha3Checksum,
            Instant occurredAt
    ) {}

    private static final class VenueCounter {
        int consecutiveFailures;
        long totalFailures;
        long totalSuccesses;
        Instant openUntil;
    }

    private final int failureThreshold;
    private final long openDurationSeconds;
    private final AtomicBoolean globalKillSwitch = new AtomicBoolean(false);
    private final Set<String> venueKillSwitches = ConcurrentHashMap.newKeySet();
    private final Map<String, VenueCounter> counters = new ConcurrentHashMap<>();
    private final List<KillSwitchAuditEntry> auditLog = new CopyOnWriteArrayList<>();

    @Autowired
    public ExchangeCircuitBreakerAndKillSwitchService(
            @Value("${oenexa.exchange.circuit-breaker.failure-threshold:5}") int failureThreshold,
            @Value("${oenexa.exchange.circuit-breaker.open-duration-seconds:30}") long openDurationSeconds
    ) {
        if (failureThreshold <= 0 || openDurationSeconds <= 0) {
            throw new IllegalArgumentException("failureThreshold and openDurationSeconds must be positive");
        }
        this.failureThreshold = failureThreshold;
        this.openDurationSeconds = openDurationSeconds;
    }

    public void recordSuccess(String venue) {
        String key = normalizeVenue(venue);
        VenueCounter c = counters.computeIfAbsent(key, k -> new VenueCounter());
        synchronized (c) {
            c.totalSuccesses++;
            c.consecutiveFailures = 0;
            c.openUntil = null;
        }
    }

    public VenueCircuitMetrics recordFailure(String venue, String reason, Instant now) {
        String key = normalizeVenue(venue);
        VenueCounter c = counters.computeIfAbsent(key, k -> new VenueCounter());
        synchronized (c) {
            c.totalFailures++;
            c.consecutiveFailures++;
            if (c.consecutiveFailures >= failureThreshold) {
                c.openUntil = now.plusSeconds(openDurationSeconds);
                appendAudit(key, "CIRCUIT_OPENED", "SYSTEM_BREAKER", reason == null ? "failure threshold exceeded" : reason, now);
            }
            return snapshot(key, c, now);
        }
    }

    public boolean isTradingAllowed(String venue, Instant now) {
        if (globalKillSwitch.get()) {
            return false;
        }
        String key = normalizeVenue(venue);
        if (venueKillSwitches.contains(key)) {
            return false;
        }
        VenueCounter c = counters.get(key);
        if (c == null) {
            return true;
        }
        synchronized (c) {
            return c.openUntil == null || !now.isBefore(c.openUntil);
        }
    }

    public KillSwitchAuditEntry engageGlobalKillSwitch(String actor, String reason) {
        globalKillSwitch.set(true);
        return appendAudit("GLOBAL", "KILL_SWITCH_ENGAGED", actor, reason, Instant.now());
    }

    public KillSwitchAuditEntry releaseGlobalKillSwitch(String actor, String reason) {
        globalKillSwitch.set(false);
        return appendAudit("GLOBAL", "KILL_SWITCH_RELEASED", actor, reason, Instant.now());
    }

    public KillSwitchAuditEntry engageVenueKillSwitch(String venue, String actor, String reason) {
        String key = normalizeVenue(venue);
        venueKillSwitches.add(key);
        return appendAudit(key, "VENUE_KILL_SWITCH_ENGAGED", actor, reason, Instant.now());
    }

    public KillSwitchAuditEntry releaseVenueKillSwitch(String venue, String actor, String reason) {
        String key = normalizeVenue(venue);
        venueKillSwitches.remove(key);
        return appendAudit(key, "VENUE_KILL_SWITCH_RELEASED", actor, reason, Instant.now());
    }

    public VenueCircuitMetrics getVenueMetrics(String venue, Instant now) {
        String key = normalizeVenue(venue);
        VenueCounter c = counters.computeIfAbsent(key, k -> new VenueCounter());
        synchronized (c) {
            return snapshot(key, c, now);
        }
    }

    public List<KillSwitchAuditEntry> getAuditLog() {
        return List.copyOf(auditLog);
    }

    private VenueCircuitMetrics snapshot(String key, VenueCounter c, Instant now) {
        BreakerState state;
        if (c.openUntil == null) {
            state = BreakerState.CLOSED;
        } else if (now.isBefore(c.openUntil)) {
            state = BreakerState.OPEN;
        } else {
            state = BreakerState.HALF_OPEN;
        }
        return new VenueCircuitMetrics(
                key, state, c.consecutiveFailures, c.totalFailures, c.totalSuccesses,
                globalKillSwitch.get() || venueKillSwitches.contains(key), c.openUntil
        );
    }

    private KillSwitchAuditEntry appendAudit(String scope, String action, String actor, String reason, Instant now) {
        if (actor == null || actor.isBlank()) {
            throw new IllegalArgumentException("actor is required for kill-switch audit log");
        }
        String safeReason = (reason == null || reason.isBlank()) ? "unspecified" : reason.trim();
        String auditId = UUID.randomUUID().toString();
        String checksum = CryptoUtils.sha3_256(auditId + "|" + scope + "|" + action + "|" + actor.trim() + "|" + safeReason + "|" + now);
        KillSwitchAuditEntry entry = new KillSwitchAuditEntry(auditId, scope, action, actor.trim(), safeReason, checksum, now);
        auditLog.add(entry);
        log.warn("Exchange safety audit: scope={}, action={}, actor={}, reason={}, sha3={}",
                scope, action, entry.actor(), safeReason, checksum);
        return entry;
    }

    private static String normalizeVenue(String venue) {
        if (venue == null || venue.isBlank()) {
            throw new IllegalArgumentException("venue is required");
        }
        return venue.trim().toUpperCase(Locale.ROOT);
    }
}
