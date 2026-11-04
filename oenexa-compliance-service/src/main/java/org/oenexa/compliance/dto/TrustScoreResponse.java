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
    String auditSignature,
    LocalDateTime updatedAt
) {}
