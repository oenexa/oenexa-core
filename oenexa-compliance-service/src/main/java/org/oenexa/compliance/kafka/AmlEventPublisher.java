package org.oenexa.compliance.kafka;

import org.oenexa.common.event.PlatformEvent;

public interface AmlEventPublisher {
    void publishAlertCreated(PlatformEvent event);
    void publishSarFiled(PlatformEvent event);
}
