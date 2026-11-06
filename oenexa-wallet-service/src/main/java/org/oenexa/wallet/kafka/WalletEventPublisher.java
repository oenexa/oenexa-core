package org.oenexa.wallet.kafka;

import org.oenexa.common.event.PlatformEvent;

public interface WalletEventPublisher {
    void publishWalletEvent(String eventType, PlatformEvent event);
}
