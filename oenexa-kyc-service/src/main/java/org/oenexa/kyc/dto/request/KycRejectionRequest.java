package org.oenexa.kyc.dto.request;

import jakarta.validation.constraints.NotBlank;

public record KycRejectionRequest(
    @NotBlank String adminId,
    @NotBlank String rejectionReason,
    String rejectionCode
) {}
