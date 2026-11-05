package org.oenexa.compliance.dto;

import org.oenexa.common.constant.ComplianceDecision;

import java.time.LocalDateTime;
import java.util.List;

public record CorporateKybDto(
    String businessId,
    String companyRegistrationNumber,
    String legalName,
    String jurisdiction,
    boolean registrationVerified,
    boolean uboIdentified,
    boolean directorsVerified,
    String uboDetails,
    String corporateRiskRating,
    ComplianceDecision decision,
    LocalDateTime updatedAt,
    String tradeRegistryName,
    String taxId,
    String businessType,
    String industryCategory,
    int riskScore,
    String decisionReason,
    String auditSignature,
    List<UboResolutionDto> ubos
) {
    public CorporateKybDto(
            String businessId,
            String companyRegistrationNumber,
            String legalName,
            String jurisdiction,
            boolean registrationVerified,
            boolean uboIdentified,
            boolean directorsVerified,
            String uboDetails,
            String corporateRiskRating,
            ComplianceDecision decision,
            LocalDateTime updatedAt
    ) {
        this(
                businessId,
                companyRegistrationNumber,
                legalName,
                jurisdiction,
                registrationVerified,
                uboIdentified,
                directorsVerified,
                uboDetails,
                corporateRiskRating,
                decision,
                updatedAt,
                null,
                null,
                null,
                null,
                "LOW".equals(corporateRiskRating) ? 100 : ("MEDIUM".equals(corporateRiskRating) ? 350 : 800),
                null,
                null,
                List.of()
        );
    }
}
