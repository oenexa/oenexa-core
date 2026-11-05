package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;

public record AccountTakeoverEvaluationRequest(
        @NotBlank(message = "Customer ID is required")
        String customerId,

        String ipAddress,
        String deviceFingerprint,
        boolean isNewDevice,
        boolean isNewIp,
        int failedLoginCount10m,
        int distinctIpsCount10m,
        long secondsSincePasswordReset,
        long secondsSinceMfaReset,
        String requestedAction
) {
    public AccountTakeoverEvaluationRequest(
            String customerId,
            String ipAddress,
            String deviceFingerprint,
            boolean isNewDevice,
            boolean isNewIp,
            String requestedAction
    ) {
        this(customerId, ipAddress, deviceFingerprint, isNewDevice, isNewIp, 0, 0, -1, -1, requestedAction);
    }
}
