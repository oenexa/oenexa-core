package org.oenexa.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.oenexa.common.constant.IdentityType;

public record IdentityCreationRequest(
    @NotBlank(message = "Customer ID is required")
    String customerId,

    @NotBlank(message = "Identity number is required")
    String identityNumber,

    @NotNull(message = "Identity type is required")
    IdentityType identityType,

    @NotBlank(message = "Country code is required")
    String countryCode
) {}
