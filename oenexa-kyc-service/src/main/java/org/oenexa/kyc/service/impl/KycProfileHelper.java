package org.oenexa.kyc.service.impl;

import org.oenexa.common.constant.KycLevel;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.kyc.entity.DueDiligenceType;
import org.oenexa.kyc.entity.KycProfileEntity;
import org.oenexa.kyc.entity.KycStatus;
import org.oenexa.kyc.entity.KycTier;
import org.oenexa.kyc.entity.RiskBand;
import org.oenexa.kyc.repository.KycProfileRepository;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Shared profile lookup and initialization helper for KYC services.
 */
@Component
public class KycProfileHelper {

    private static final String PROFILE_NOT_FOUND = "KYC profile not found";

    private final KycProfileRepository kycProfileRepository;

    public KycProfileHelper(KycProfileRepository kycProfileRepository) {
        this.kycProfileRepository = kycProfileRepository;
    }

    public KycProfileEntity findProfileOrThrow(UUID userId) {
        return kycProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException(PROFILE_NOT_FOUND));
    }

    public KycProfileEntity getOrCreateProfile(UUID userId) {
        return kycProfileRepository.findByUserId(userId)
                .orElseGet(() -> {
                    KycProfileEntity newProfile = new KycProfileEntity();
                    newProfile.setUserId(userId);
                    newProfile.setStatus(KycStatus.PENDING);
                    newProfile.setCurrentTier(KycTier.TIER_0_UNVERIFIED);
                    newProfile.setKycLevel(KycLevel.LEVEL_1);
                    newProfile.setDueDiligenceType(DueDiligenceType.CDD);
                    newProfile.setRiskScore(0);
                    newProfile.setRiskBand(RiskBand.LOW_RISK);
                    newProfile.setTrustScore(0);
                    newProfile.setReviewRequired(false);
                    return kycProfileRepository.save(newProfile);
                });
    }
}
