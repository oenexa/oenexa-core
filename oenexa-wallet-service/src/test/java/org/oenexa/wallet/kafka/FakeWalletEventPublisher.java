package org.oenexa.wallet.kafka;

import org.oenexa.common.event.PlatformEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class FakeWalletEventPublisher implements WalletEventPublisher {
    private final List<PlatformEvent> publishedEvents = new ArrayList<>();

    @Override
    public void publishWalletEvent(String eventType, PlatformEvent event) {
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
