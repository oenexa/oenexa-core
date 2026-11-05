package org.oenexa.compliance.kafka;

import org.oenexa.common.event.PlatformEvent;

public interface FraudComplianceEventPublisher {
    void publishFraudEvaluated(PlatformEvent event);
    void publishHighRiskDetected(PlatformEvent event);
    void publishActionTriggered(PlatformEvent event);
}
