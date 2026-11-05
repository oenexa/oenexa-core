package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;

public record CorporateOfficerDto(
    String officerId,

    @NotBlank(message = "Business ID is required")
    String businessId,

    @NotBlank(message = "Officer name is required")
    String name,

    @NotBlank(message = "Role is required")
    String role, // DIRECTOR, MANAGING_DIRECTOR, CEO, CFO, CHAIRMAN, SECRETARY

    String dateOfBirth,
    String nationality,
    String residenceCountry,
    String identificationType,
    String identificationNumber,
    boolean isPep,
    boolean isSanctionListed,
    boolean isDisqualified,
    String verificationStatus,
    LocalDateTime verifiedAt
) {
    public CorporateOfficerDto(
            String officerId,
            String businessId,
            String name,
            String role,
            String dateOfBirth,
            String nationality,
            String residenceCountry,
            boolean isPep,
            boolean isSanctionListed,
            boolean isDisqualified
    ) {
        this(officerId, businessId, name, role, dateOfBirth, nationality, residenceCountry, "PASSPORT", null, isPep, isSanctionListed, isDisqualified, "VERIFIED", LocalDateTime.now());
    }
}
