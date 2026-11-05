package org.oenexa.compliance.kafka;

import org.oenexa.common.event.PlatformEvent;

public interface BlockchainComplianceEventPublisher {
    void publishWalletScreened(PlatformEvent event);
    void publishSanctionExposure(PlatformEvent event);
    void publishTravelRuleInitiated(PlatformEvent event);
    void publishTravelRuleCompleted(PlatformEvent event);
}
