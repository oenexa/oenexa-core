package org.oenexa.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.oenexa.common.constant.IdentityType;

import java.time.LocalDate;

public record DocumentUploadDtoRequest(
    String identityId,

    @NotBlank(message = "Customer ID is required")
    String customerId,

    @NotNull(message = "Document type is required")
    IdentityType documentType,

    @NotBlank(message = "Document number is required")
    String documentNumber,

    @NotBlank(message = "Issuing country is required")
    String issuingCountry,

    LocalDate issueDate,

    @NotNull(message = "Expiration date is required")
    LocalDate expirationDate,

    String storageReference,
    String mrzData
) {}
