package org.oenexa.compliance.dto;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum FraudAction {
    ALLOW("Permit action without friction"),
    STEP_UP_CHALLENGE("Require mandatory biometric or hardware security token step-up"),
    MANUAL_REVIEW("Hold transaction and assign to Fraud Operations queue"),
    FREEZE_IMMEDIATE("Block transaction immediately and lock related withdrawal channels");

    private final String description;
}
