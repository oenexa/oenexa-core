package org.oenexa.common.dto;

import org.oenexa.common.constant.BlockchainRiskCategory;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.constant.KycVerificationLevel;
import org.oenexa.common.constant.TrustTier;

import java.time.Instant;
import java.util.List;

public record ComplianceEvaluationResult(
    String evaluationId,
    String entityId,
    String correlationId,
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
    Instant timestamp
) {
    public static ComplianceEvaluationResult approved(
            String evaluationId,
            String entityId,
            String correlationId,
            int trustScore,
            KycVerificationLevel kycLevel,
            String auditSignature) {
        return new ComplianceEvaluationResult(
                evaluationId,
                entityId,
                correlationId,
                true,
                ComplianceDecision.APPROVED,
                trustScore,
                TrustTier.fromScore(trustScore),
                kycLevel,
                true,
                true,
                0,
                0,
                BlockchainRiskCategory.LOW,
                List.of(),
                auditSignature,
                Instant.now()
        );
    }

    public static ComplianceEvaluationResult rejected(
            String evaluationId,
            String entityId,
            String correlationId,
            int trustScore,
            KycVerificationLevel kycLevel,
            List<String> violations,
            String auditSignature) {
        return new ComplianceEvaluationResult(
                evaluationId,
                entityId,
                correlationId,
                false,
                ComplianceDecision.REJECTED,
                trustScore,
                TrustTier.fromScore(trustScore),
                kycLevel,
                false,
                false,
                850,
                800,
                BlockchainRiskCategory.CRITICAL,
                violations,
                auditSignature,
                Instant.now()
        );
    }
}
