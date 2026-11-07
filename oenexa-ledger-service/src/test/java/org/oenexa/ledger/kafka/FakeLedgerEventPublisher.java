package org.oenexa.ledger.kafka;

import org.oenexa.common.event.PlatformEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class FakeLedgerEventPublisher implements LedgerEventPublisher {
    private final List<PlatformEvent> publishedEvents = new ArrayList<>();

    @Override
    public void publishLedgerEvent(String eventType, PlatformEvent event) {
        if (event != null) {
            publishedEvents.add(event);
        }
    }

    public List<PlatformEvent> getPublishedEvents() {
        return Collections.unmodifiableList(publishedEvents);
    }

    public void clear() {
        publishedEvents.clear();
    }
}
