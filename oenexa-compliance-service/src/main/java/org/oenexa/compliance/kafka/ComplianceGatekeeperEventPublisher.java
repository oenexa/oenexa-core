package org.oenexa.compliance.kafka;

import org.oenexa.common.event.PlatformEvent;

public interface ComplianceGatekeeperEventPublisher {
    void publishGatekeeperEvaluated(PlatformEvent event);
    void publishAccessPermitted(PlatformEvent event);
    void publishAccessDenied(PlatformEvent event);
}
