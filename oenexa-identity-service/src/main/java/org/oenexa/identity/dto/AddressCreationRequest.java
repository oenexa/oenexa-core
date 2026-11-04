package org.oenexa.identity.dto;

import jakarta.validation.constraints.NotBlank;

public record AddressCreationRequest(
    @NotBlank(message = "Customer ID is required")
    String customerId,

    @NotBlank(message = "Address line 1 is required")
    String addressLine1,

    String addressLine2,

    @NotBlank(message = "Postal code is required")
    String postalCode,

    @NotBlank(message = "City is required")
    String city,

    String state,

    @NotBlank(message = "Country is required")
    String country
) {}
