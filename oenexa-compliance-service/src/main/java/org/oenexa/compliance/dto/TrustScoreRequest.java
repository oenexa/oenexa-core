package org.oenexa.compliance.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record TrustScoreRequest(
    @NotBlank(message = "Customer ID is required")
    String customerId,

    @Min(0) @Max(1000)
    int identityScore,

    @Min(0) @Max(1000)
    int deviceScore,

    @Min(0) @Max(1000)
    int fraudScore,

    @Min(0) @Max(1000)
    int riskScore,

    @Min(0) @Max(1000)
    int amlScore,

    @Min(0) @Max(1000)
    int behavioralScore,

    @Min(0) @Max(1000)
    int complianceScore
) {}
