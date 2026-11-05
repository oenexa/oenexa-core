package org.oenexa.compliance.kafka;

import org.oenexa.common.event.PlatformEvent;

public interface KybEventPublisher {
    void publishKybVerified(PlatformEvent event);
    void publishKybRejected(PlatformEvent event);
    void publishUboIdentified(PlatformEvent event);
}
