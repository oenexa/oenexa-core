package org.oenexa.identity.dto;

import jakarta.validation.constraints.NotBlank;

public record BiometricVerificationDtoRequest(
    @NotBlank(message = "Customer ID is required")
    String customerId,

    @NotBlank(message = "Selfie image data is required")
    String selfieBase64,

    String documentPhotoBase64,
    String activeLivenessChallenge,
    String activeLivenessResponse
) {}
