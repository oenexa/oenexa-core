package org.oenexa.kyc.dto.response;

import org.oenexa.common.constant.KycLevel;
import org.oenexa.kyc.entity.DueDiligenceType;
import org.oenexa.kyc.entity.KycStatus;
import org.oenexa.kyc.entity.KycTier;
import org.oenexa.kyc.entity.RiskBand;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record RealKycOverviewDto(
        UUID userId,
        KycStatus status,
        KycTier currentTier,
        KycLevel kycLevel,
        DueDiligenceType dueDiligenceType,
        BigDecimal dailyLimit,
        BigDecimal monthlyLimit,
        BigDecimal remainingDailyLimit,
        String legalName,
        String country,
        String nationality,
        LocalDate dateOfBirth,
        String idType,
        String idDocumentNumber,
        boolean tier1Completed,
        boolean tier2Completed,
        boolean tier3Completed,
        boolean tier4Completed,
        boolean biometricVerified,
        int livenessScore,
        int faceMatchScore,
        boolean sanctionsCleared,
        boolean pepCleared,
        int riskScore,
        RiskBand riskBand,
        int trustScore,
        String rejectionReason,
        Instant approvedAt,
        String approvedBy
) {}
