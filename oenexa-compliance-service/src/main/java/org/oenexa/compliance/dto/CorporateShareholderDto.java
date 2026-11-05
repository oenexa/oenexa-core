package org.oenexa.compliance.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record CorporateShareholderDto(
    String shareholderId,

    @NotBlank(message = "Business ID is required")
    String businessId,

    @NotBlank(message = "Owner entity ID is required")
    String ownerEntityId,

    @NotBlank(message = "Owner name is required")
    String ownerName,

    @NotBlank(message = "Owner type is required (INDIVIDUAL or CORPORATE)")
    String ownerType,

    @NotNull(message = "Direct percentage is required")
    @DecimalMin(value = "0.01", message = "Percentage must be positive")
    @DecimalMax(value = "100.00", message = "Percentage cannot exceed 100")
    BigDecimal directPercentage,

    BigDecimal votingRightsPercentage,
    String shareClass,
    boolean isNominee,
    String jurisdiction,
    boolean isPep,
    boolean isSanctionListed
) {
    public CorporateShareholderDto(
            String shareholderId,
            String businessId,
            String ownerEntityId,
            String ownerName,
            String ownerType,
            BigDecimal directPercentage,
            String jurisdiction,
            boolean isPep,
            boolean isSanctionListed
    ) {
        this(shareholderId, businessId, ownerEntityId, ownerName, ownerType, directPercentage, directPercentage, "ORDINARY", false, jurisdiction, isPep, isSanctionListed);
    }
}
