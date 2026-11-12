package org.oenexa.common.event;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Canonical cross-product OENEXA Kafka event envelope matching Enterprise Blueprint v1.
 */
public record OenexaEventEnvelope<T>(
        String schemaVersion,
        String eventId,
        String eventType,
        Instant occurredAt,
        String correlationId,
        String producer,
        String subjectUserId,
        String idempotencyKey,
        T payload
) {
    public static final String CURRENT_SCHEMA_VERSION = "1.0";

    public static <T> OenexaEventEnvelope<T> of(
            String producer,
            String eventType,
            String subjectUserId,
            String correlationId,
            String idempotencyKey,
            T payload
    ) {
        Objects.requireNonNull(producer, "producer must not be null");
        Objects.requireNonNull(eventType, "eventType must not be null");
        String resolvedId = "evt_" + UUID.randomUUID().toString().replace("-", "");
        String resolvedCorrelation = (correlationId != null && !correlationId.isBlank())
                ? correlationId
                : "corr_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        String resolvedIdempotency = (idempotencyKey != null && !idempotencyKey.isBlank())
                ? idempotencyKey
                : resolvedId;
        return new OenexaEventEnvelope<>(
                CURRENT_SCHEMA_VERSION,
                resolvedId,
                eventType,
                Instant.now(),
                resolvedCorrelation,
                producer,
                subjectUserId,
                resolvedIdempotency,
                payload
        );
    }
}
