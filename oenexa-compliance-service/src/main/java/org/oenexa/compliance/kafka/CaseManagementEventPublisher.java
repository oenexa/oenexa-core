package org.oenexa.compliance.kafka;

import org.oenexa.common.event.PlatformEvent;

public interface CaseManagementEventPublisher {
    void publishCaseCreated(PlatformEvent event);
    void publishCaseStatusChanged(PlatformEvent event);
    void publishCaseEscalated(PlatformEvent event);
    void publishEvidenceAttached(PlatformEvent event);
    void publishCaseClosed(PlatformEvent event);
}
