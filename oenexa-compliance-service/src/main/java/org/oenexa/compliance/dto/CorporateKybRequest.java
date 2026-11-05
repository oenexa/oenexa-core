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

    String tradeRegistryName,
    String taxId,
    String registeredAddress,
    String businessType,
    String industryCategory,
    String uboDetails,
    boolean verifyDirectors
) {
    public CorporateKybRequest(
            String businessId,
            String companyRegistrationNumber,
            String legalName,
            String jurisdiction,
            String uboDetails,
            boolean verifyDirectors
    ) {
        this(businessId, companyRegistrationNumber, legalName, jurisdiction, null, null, null, null, null, uboDetails, verifyDirectors);
    }
}
