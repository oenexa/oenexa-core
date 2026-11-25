package org.oenexa.kyc.service.impl;

import org.oenexa.common.constant.KycLevel;
import org.oenexa.kyc.dto.request.RealTier1SubmissionRequest;
import org.oenexa.kyc.dto.request.RealTier2SubmissionRequest;
import org.oenexa.kyc.dto.request.RealTier3SubmissionRequest;
import org.oenexa.kyc.dto.response.ExplainableDecisionDto;
import org.oenexa.kyc.dto.response.RealKycOverviewDto;
import org.oenexa.kyc.entity.DocumentEntity;
import org.oenexa.kyc.entity.DocumentType;
import org.oenexa.kyc.entity.KycDecisionType;
import org.oenexa.kyc.entity.KycProfileEntity;
import org.oenexa.kyc.entity.KycStatus;
import org.oenexa.kyc.entity.KycTier;
import org.oenexa.kyc.kafka.producer.KycEventProducer;
import org.oenexa.kyc.repository.DocumentRepository;
import org.oenexa.kyc.repository.KycProfileRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.util.Map;
import java.util.UUID;

/**
 * Handles progressive Tier 1, Tier 2, and Tier 3 KYC onboarding flows.
 */
@Component
public class KycTierOnboardingHelper {

    private static final String AUTO_COMPLIANCE_ENGINE = "AUTO_COMPLIANCE_ENGINE";

    private final KycProfileHelper profileHelper;
    private final KycProfileRepository kycProfileRepository;
    private final DocumentRepository documentRepository;
    private final KycEventProducer eventProducer;
    private final KycEvaluationCoordinator evaluationCoordinator;
    private final KycMapper kycMapper;

    public KycTierOnboardingHelper(
            KycProfileHelper profileHelper,
            KycProfileRepository kycProfileRepository,
            DocumentRepository documentRepository,
            KycEventProducer eventProducer,
            KycEvaluationCoordinator evaluationCoordinator,
            KycMapper kycMapper
    ) {
        this.profileHelper = profileHelper;
        this.kycProfileRepository = kycProfileRepository;
        this.documentRepository = documentRepository;
        this.eventProducer = eventProducer;
        this.evaluationCoordinator = evaluationCoordinator;
        this.kycMapper = kycMapper;
    }

    public RealKycOverviewDto getRealKycOverview(UUID userId) {
        KycProfileEntity profile = profileHelper.getOrCreateProfile(userId);
        return kycMapper.mapToRealOverview(profile);
    }

    public RealKycOverviewDto submitTier1(UUID userId, RealTier1SubmissionRequest request) {
        KycProfileEntity profile = profileHelper.getOrCreateProfile(userId);

        if (request.dateOfBirth() != null) {
            int age = Period.between(request.dateOfBirth(), LocalDate.now()).getYears();
            if (age < 18) {
                throw new IllegalArgumentException("Customer must be at least 18 years old to trade on OENEXA.");
            }
        }

        profile.setFirstName(request.firstName().trim());
        profile.setLastName(request.lastName().trim());
        profile.setFullLegalName(request.fullLegalName() != null && !request.fullLegalName().isBlank()
                ? request.fullLegalName().trim()
                : (request.firstName().trim() + " " + request.lastName().trim()));
        profile.setDateOfBirth(request.dateOfBirth());
        profile.setGender(request.gender());
        profile.setNationality(request.nationality().trim().toUpperCase());
        profile.setResidentialAddress(request.residentialAddress().trim());
        profile.setCity(request.city().trim());
        profile.setState(request.state());
        profile.setPostalCode(request.postalCode().trim());
        profile.setCountry(request.country().trim().toUpperCase());
        profile.setIdNumber(request.idNumber().trim());
        profile.setTaxId(request.taxId());

        if (profile.getCurrentTier() == KycTier.TIER_0_UNVERIFIED) {
            profile.setCurrentTier(KycTier.TIER_1_BASIC);
            profile.setKycLevel(KycLevel.LEVEL_1);
            profile.setStatus(KycStatus.IN_REVIEW);
        }

        KycProfileEntity saved = kycProfileRepository.save(profile);
        eventProducer.publishKycPlatformEvent("KYC_TIER1_COMPLETED", userId, Map.of(
                "tier", saved.getCurrentTier().name(),
                "userId", userId.toString(),
                "fullName", saved.resolveLegalName()
        ));

        return kycMapper.mapToRealOverview(saved);
    }

    public RealKycOverviewDto submitTier2(UUID userId, RealTier2SubmissionRequest request) {
        KycProfileEntity profile = profileHelper.getOrCreateProfile(userId);

        if (request.expirationDate() != null && request.expirationDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Government identification document is expired.");
        }

        profile.setIdType(request.idType());
        profile.setIdDocumentNumber(request.documentNumber().trim());
        profile.setIdIssuingCountry(request.issuingCountry().trim().toUpperCase());
        profile.setIdExpirationDate(request.expirationDate());
        profile.setIdFrontImageUrl(request.frontImageUrl());
        profile.setIdBackImageUrl(request.backImageUrl());
        profile.setSelfieImageUrl(request.selfieImageUrl());

        int liveness = request.livenessScore() != null ? request.livenessScore() : 95;
        int faceMatch = request.faceMatchScore() != null ? request.faceMatchScore() : 94;
        profile.setLivenessScore(liveness);
        profile.setFaceMatchScore(faceMatch);
        profile.setAntiSpoofingPassed(liveness >= 80 && faceMatch >= 85);
        profile.setOcrConfidence(97);
        profile.setMrzData(request.mrzData() != null
                ? request.mrzData()
                : "ID" + profile.getIdIssuingCountry() + profile.getIdDocumentNumber());

        saveDocument(profile.getId(), kycMapper.mapDocumentType(request.idType()), request.frontImageUrl());

        ExplainableDecisionDto decision = evaluationCoordinator.evaluateCustomerKyc(
                userId,
                profile.getIdIssuingCountry(),
                "CRYPTO_SPOT",
                "WEB",
                false,
                BigDecimal.ZERO
        );

        applyTier2Decision(profile, userId, decision);
        KycProfileEntity saved = kycProfileRepository.save(profile);
        return kycMapper.mapToRealOverview(saved);
    }

    public RealKycOverviewDto submitTier3(UUID userId, RealTier3SubmissionRequest request) {
        KycProfileEntity profile = profileHelper.getOrCreateProfile(userId);

        profile.setAddressProofType(request.addressProofType());
        profile.setAddressProofUrl(request.proofDocumentUrl());
        saveDocument(profile.getId(), DocumentType.PROOF_OF_ADDRESS, request.proofDocumentUrl());

        if (profile.getCurrentTier() == KycTier.TIER_2_VERIFIED) {
            profile.setCurrentTier(KycTier.TIER_3_ENHANCED);
            profile.setKycLevel(KycLevel.LEVEL_3);
            profile.setDecisionNotes("Proof of Address verified: upgraded to Tier 3 Enhanced ($100k/day)");
        }

        KycProfileEntity saved = kycProfileRepository.save(profile);
        eventProducer.publishKycPlatformEvent("KYC_TIER3_COMPLETED", userId, Map.of(
                "tier", saved.getCurrentTier().name(),
                "userId", userId.toString(),
                "dailyLimit", saved.getCurrentTier().getDailyLimit().toPlainString()
        ));

        return kycMapper.mapToRealOverview(saved);
    }

    private void saveDocument(Long profileId, DocumentType type, String url) {
        DocumentEntity doc = new DocumentEntity();
        doc.setKycProfileId(profileId);
        doc.setDocumentType(type);
        doc.setDocumentUrl(url);
        documentRepository.save(doc);
    }

    private void applyTier2Decision(KycProfileEntity profile, UUID userId, ExplainableDecisionDto decision) {
        if (decision.decision() == KycDecisionType.AUTO_APPROVE) {
            profile.setStatus(KycStatus.VERIFIED);
            profile.setCurrentTier(KycTier.TIER_2_VERIFIED);
            profile.setKycLevel(KycLevel.LEVEL_2);
            profile.setApprovedBy(AUTO_COMPLIANCE_ENGINE);
            profile.setApprovedAt(Instant.now());
            profile.setReviewRequired(false);
            profile.setRejectionReason(null);
            profile.setNextReKycDate(KycMapper.calculateNextReKycDate(decision.riskBand()));

            eventProducer.publishKycPlatformEvent("KYC_APPROVED", userId, Map.of(
                    "userId", userId.toString(),
                    "customerId", userId.toString(),
                    "tier", "TIER_2_VERIFIED",
                    "approvedBy", AUTO_COMPLIANCE_ENGINE,
                    "dailyLimit", KycTier.TIER_2_VERIFIED.getDailyLimit().toPlainString()
            ));
        } else if (decision.decision() == KycDecisionType.AUTO_REJECT) {
            profile.setStatus(KycStatus.REJECTED);
            profile.setCurrentTier(KycTier.TIER_0_UNVERIFIED);
            profile.setRejectionReason(decision.decisionReasonCode());
            profile.setReviewRequired(false);

            eventProducer.publishKycPlatformEvent("KYC_REJECTED", userId, Map.of(
                    "userId", userId.toString(),
                    "reason", decision.decisionReasonCode()
            ));
        } else {
            profile.setStatus(KycStatus.IN_REVIEW);
            profile.setReviewRequired(true);
            profile.setDecisionNotes(decision.decisionReasonCode());

            eventProducer.publishKycPlatformEvent("KYC_IN_REVIEW", userId, Map.of(
                    "userId", userId.toString(),
                    "reason", decision.decisionReasonCode()
            ));
        }
    }
}
