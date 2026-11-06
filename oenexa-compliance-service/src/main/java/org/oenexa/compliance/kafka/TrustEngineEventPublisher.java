package org.oenexa.compliance.kafka;

import org.oenexa.common.event.PlatformEvent;

public interface TrustEngineEventPublisher {
    void publishTrustEvaluated(PlatformEvent event);
}
