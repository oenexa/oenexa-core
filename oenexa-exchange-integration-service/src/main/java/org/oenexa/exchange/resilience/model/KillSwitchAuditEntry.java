package org.oenexa.exchange.resilience.model;

import java.time.Instant;

/**
 * Tamper-evident SHA3-256 audit log entry emitted on kill-switch and circuit-breaker state transitions.
 */
public record KillSwitchAuditEntry(
        String auditId,
        String scope,
        String action,
        String actor,
        String reason,
        String sha3Checksum,
        Instant occurredAt
) {}
