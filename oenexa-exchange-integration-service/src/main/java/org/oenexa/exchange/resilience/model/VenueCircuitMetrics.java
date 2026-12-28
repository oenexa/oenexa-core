package org.oenexa.exchange.resilience.model;

import java.time.Instant;

/**
 * Real-time circuit-breaker health and kill-switch metrics snapshot for an exchange venue.
 */
public record VenueCircuitMetrics(
        String venue,
        BreakerState state,
        int consecutiveFailures,
        long totalFailures,
        long totalSuccesses,
        boolean killSwitchActive,
        Instant openUntil
) {}
