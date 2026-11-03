package org.oenexa.kyc.dto.response;

import org.oenexa.kyc.entity.KycStatus;
import org.oenexa.kyc.entity.KycTier;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record KycProfileDto(
        Long id,
        UUID userId,
        KycStatus status,
        KycTier currentTier,
        BigDecimal dailyLimit,
        BigDecimal monthlyLimit,
        String rejectionReason,
        String providerReferenceId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<DocumentDto> documents
) {
    public KycProfileDto(
            Long id,
            UUID userId,
            KycStatus status,
            String rejectionReason,
            String providerReferenceId,
            LocalDateTime createdAt,
            LocalDateTime updatedAt,
            List<DocumentDto> documents
    ) {
        this(
                id,
                userId,
                status,
                status == KycStatus.VERIFIED ? KycTier.TIER_1_BASIC : KycTier.TIER_0_UNVERIFIED,
                status == KycStatus.VERIFIED ? KycTier.TIER_1_BASIC.getDailyLimit() : BigDecimal.ZERO,
                status == KycStatus.VERIFIED ? KycTier.TIER_1_BASIC.getMonthlyLimit() : BigDecimal.ZERO,
                rejectionReason,
                providerReferenceId,
                createdAt,
                updatedAt,
                documents
        );
    }
}
