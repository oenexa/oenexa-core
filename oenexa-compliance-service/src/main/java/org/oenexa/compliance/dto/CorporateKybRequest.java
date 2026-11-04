package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;

public record CorporateKybRequest(
    @NotBlank(message = "Business ID is required")
    String businessId,

    @NotBlank(message = "Company registration number is required")
    String companyRegistrationNumber,

    @NotBlank(message = "Legal name is required")
    String legalName,

    @NotBlank(message = "Jurisdiction is required")
    String jurisdiction,

    String uboDetails,
    boolean verifyDirectors
) {}
