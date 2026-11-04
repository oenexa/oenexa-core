package org.oenexa.compliance.dto;

import org.oenexa.common.constant.ComplianceDecision;

import java.time.LocalDateTime;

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
    LocalDateTime updatedAt
) {}
