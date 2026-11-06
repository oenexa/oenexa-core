package org.oenexa.compliance.dto;

import org.oenexa.common.constant.BlockchainRiskCategory;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.constant.KycVerificationLevel;
import org.oenexa.common.constant.TrustTier;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record GatekeeperEvaluationDto(
    String evaluationId,
    String customerId,
    String correlationId,
    String financialAction,
    BigDecimal amount,
    String currency,
    String walletAddress,
    String network,
    String deviceId,
    boolean approved,
    ComplianceDecision decision,
    int trustScore,
    TrustTier trustTier,
    KycVerificationLevel kycLevel,
    boolean sanctionsScreeningPassed,
    boolean pepScreeningPassed,
    int fraudScore,
    int amlRiskScore,
    BlockchainRiskCategory blockchainRisk,
    List<String> violations,
    String auditSignature,
    LocalDateTime createdAt
) {}
