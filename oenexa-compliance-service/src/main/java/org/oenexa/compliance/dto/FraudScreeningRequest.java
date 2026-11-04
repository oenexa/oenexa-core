package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;

public record FraudScreeningRequest(
    @NotBlank(message = "Customer ID is required")
    String customerId,

    String email,
    String ipAddress,
    String deviceFingerprint,
    boolean syntheticIdentitySignal,
    boolean deepfakeSignal,
    boolean botSignal,
    boolean accountTakeoverSignal
) {}
