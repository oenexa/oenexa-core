package org.oenexa.common.event;

import java.time.LocalDateTime;
import java.util.UUID;

public record PlatformEvent(
    String eventId,
    String correlationId,
    String customerId,
    LocalDateTime timestamp,
    String service,
    String version,
    String eventType,
    Object payload
) {
    public static PlatformEvent create(String service, String customerId, String correlationId, String eventType, Object payload) {
        return new PlatformEvent(
            "EVT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
            correlationId != null ? correlationId : UUID.randomUUID().toString(),
            customerId,
            LocalDateTime.now(),
            service,
            "1.0",
            eventType,
            payload
        );
    }
}
