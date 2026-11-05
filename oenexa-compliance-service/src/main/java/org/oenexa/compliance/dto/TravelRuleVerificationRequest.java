package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;

public record TravelRuleVerificationRequest(
        @NotBlank(message = "Transfer ID is required")
        String transferId,

        @NotBlank(message = "Verification decision is required (APPROVE or REJECT)")
        String decision,

        String verifierNotes
) {}
