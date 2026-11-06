package org.oenexa.compliance.dto;

import org.oenexa.common.constant.TrustTier;

import java.time.LocalDateTime;

public record TrustScoreResponse(
    String customerId,
    int trustScore,
    TrustTier trustTier,
    int identityScore,
    int deviceScore,
    int fraudScore,
    int riskScore,
    int amlScore,
    int behavioralScore,
    int complianceScore,
    int blockchainRiskScore,
    int kybScore,
    int accountVintageDays,
    String auditSignature,
    LocalDateTime updatedAt
) {
    public TrustScoreResponse(
        String customerId,
        int trustScore,
        TrustTier trustTier,
        int identityScore,
        int deviceScore,
        int fraudScore,
        int riskScore,
        int amlScore,
        int behavioralScore,
        int complianceScore,
        String auditSignature,
        LocalDateTime updatedAt
    ) {
        this(customerId, trustScore, trustTier, identityScore, deviceScore, fraudScore, riskScore, amlScore,
             behavioralScore, complianceScore, 0, 1000, 30, auditSignature, updatedAt);
    }
}
