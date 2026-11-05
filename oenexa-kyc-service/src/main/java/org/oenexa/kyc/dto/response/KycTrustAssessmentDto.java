package org.oenexa.kyc.dto.response;

import java.time.LocalDateTime;

public record KycTrustAssessmentDto(
    Long id,
    int identityQualityScore,
    int historicalComplianceScore,
    int behavioralStabilityScore,
    int verificationBreadthScore,
    int biometricConfidenceScore,
    int totalTrustScore,
    LocalDateTime createdAt
) {}
