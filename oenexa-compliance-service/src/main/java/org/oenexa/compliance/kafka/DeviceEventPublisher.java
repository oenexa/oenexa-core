package org.oenexa.compliance.kafka;

import org.oenexa.common.event.PlatformEvent;

public interface DeviceEventPublisher {
    void publishTelemetryRecorded(PlatformEvent event);
    void publishImpossibleTravel(PlatformEvent event);
    void publishTamperingDetected(PlatformEvent event);
}
