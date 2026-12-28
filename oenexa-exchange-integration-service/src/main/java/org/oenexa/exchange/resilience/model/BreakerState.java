package org.oenexa.exchange.resilience.model;

/**
 * Operational state of a per-venue trading circuit breaker.
 */
public enum BreakerState {
    CLOSED,
    OPEN,
    HALF_OPEN
}
