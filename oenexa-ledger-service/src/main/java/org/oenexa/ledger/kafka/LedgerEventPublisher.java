package org.oenexa.ledger.kafka;

import org.oenexa.common.event.PlatformEvent;

public interface LedgerEventPublisher {
    void publishLedgerEvent(String eventType, PlatformEvent event);
}
