package org.oenexa.common.event;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("OenexaEventEnvelope & EventTopics Contract Tests")
class OenexaEventEnvelopeTest {

    @Test
    @DisplayName("Should build canonical event envelope with auto-generated IDs and correlation metadata")
    void shouldCreateCanonicalEnvelope() {
        OenexaEventEnvelope<Map<String, Object>> event = OenexaEventEnvelope.of(
                "oengo-api",
                EventTopics.PAYMENT_AUTHORIZED,
                "usr-999",
                "corr-123",
                "idem-abc",
                Map.of("orderId", "ord_1", "amount", "24.50")
        );

        assertEquals("1.0", event.schemaVersion());
        assertTrue(event.eventId().startsWith("evt_"));
        assertEquals(EventTopics.PAYMENT_AUTHORIZED, event.eventType());
        assertNotNull(event.occurredAt());
        assertEquals("corr-123", event.correlationId());
        assertEquals("oengo-api", event.producer());
        assertEquals("usr-999", event.subjectUserId());
        assertEquals("idem-abc", event.idempotencyKey());
        assertEquals("ord_1", event.payload().get("orderId"));
    }

    @Test
    @DisplayName("Should resolve canonical DLQ topic names consistently")
    void shouldResolveDlqTopicNames() {
        assertEquals("oengo-events.dlq", EventTopics.dlqTopic(EventTopics.TOPIC_OENGO_EVENTS));
        assertEquals("ai-events.dlq", EventTopics.dlqTopic("ai-events.dlq"));
        assertThrows(IllegalArgumentException.class, () -> EventTopics.dlqTopic("  "));
    }
}
