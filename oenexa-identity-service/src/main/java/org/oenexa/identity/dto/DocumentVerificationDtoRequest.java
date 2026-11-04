package org.oenexa.identity.dto;

import jakarta.validation.constraints.NotBlank;

public record DocumentVerificationDtoRequest(
    @NotBlank(message = "Document ID is required")
    String documentId,

    String mrzData,
    String documentNumber,
    String expirationDate,
    String issuingCountry
) {}
