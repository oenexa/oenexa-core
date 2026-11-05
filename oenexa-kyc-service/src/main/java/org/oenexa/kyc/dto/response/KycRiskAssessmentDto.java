package org.oenexa.kyc.dto.response;

import org.oenexa.kyc.entity.RiskBand;

import java.time.LocalDateTime;

public record KycRiskAssessmentDto(
    Long id,
    int jurisdictionRiskScore,
    int productRiskScore,
    int channelRiskScore,
    int transactionVelocityRiskScore,
    int anonymityRiskScore,
    int pepRiskScore,
    int sanctionsRiskScore,
    int totalRiskScore,
    RiskBand riskBand,
    LocalDateTime createdAt
) {}
