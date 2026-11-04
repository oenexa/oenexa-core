package org.oenexa.kyc.dto.response;

import org.oenexa.kyc.entity.KycDecisionType;
import org.oenexa.kyc.entity.RiskBand;

import java.time.Instant;

public record ExplainableDecisionDto(
    KycDecisionType decision,
    String decisionReasonCode,
    String riskFactorBreakdown,
    String compliancePolicyVersion,
    String auditIdentifier,
    Instant decisionTimestamp,
    int riskScore,
    RiskBand riskBand,
    int trustScore
) {}
