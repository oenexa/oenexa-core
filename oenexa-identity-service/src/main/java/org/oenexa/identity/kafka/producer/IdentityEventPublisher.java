package org.oenexa.identity.kafka.producer;

import org.oenexa.common.event.PlatformEvent;

public interface IdentityEventPublisher {
    void publish(String topic, PlatformEvent event);
}
