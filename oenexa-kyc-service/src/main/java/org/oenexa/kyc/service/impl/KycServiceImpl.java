package org.oenexa.kyc.service.impl;

import org.oenexa.common.constant.KycLevel;
import org.oenexa.common.constant.SourceOfFundsType;
import org.oenexa.common.constant.SourceOfWealthType;
import org.oenexa.kyc.dto.request.*;
import org.oenexa.kyc.dto.response.*;
import org.oenexa.kyc.entity.*;
import org.oenexa.kyc.kafka.producer.KycEventProducer;
import org.oenexa.kyc.repository.DocumentRepository;
import org.oenexa.kyc.repository.KycProfileRepository;
import org.oenexa.kyc.service.KycProviderService;
import org.oenexa.kyc.service.KycService;
import org.oenexa.kyc.service.SourceOfFundsWealthService;
import org.oenexa.kyc.service.StorageService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class KycServiceImpl implements KycService {

    private final KycProfileHelper profileHelper;
    private final KycProfileRepository kycProfileRepository;
    private final DocumentRepository documentRepository;
    private final KycProviderService kycProviderService;
    private final StorageService storageService;
    private final SourceOfFundsWealthService fundsWealthService;
    private final KycEventProducer eventProducer;
    private final KycMapper kycMapper;
    private final KycEvaluationCoordinator evaluationCoordinator;
    private final KycTierOnboardingHelper tierOnboardingHelper;

    public KycServiceImpl(
            KycProfileHelper profileHelper,
            KycProfileRepository kycProfileRepository,
            DocumentRepository documentRepository,
            KycProviderService kycProviderService,
            StorageService storageService,
            SourceOfFundsWealthService fundsWealthService,
            KycEventProducer eventProducer,
            KycMapper kycMapper,
            KycEvaluationCoordinator evaluationCoordinator,
            KycTierOnboardingHelper tierOnboardingHelper
    ) {
        this.profileHelper = profileHelper;
        this.kycProfileRepository = kycProfileRepository;
        this.documentRepository = documentRepository;
        this.kycProviderService = kycProviderService;
        this.storageService = storageService;
        this.fundsWealthService = fundsWealthService;
        this.eventProducer = eventProducer;
        this.kycMapper = kycMapper;
        this.evaluationCoordinator = evaluationCoordinator;
        this.tierOnboardingHelper = tierOnboardingHelper;
    }

    @Override
    @Transactional
    public KycProfileDto getKycStatus(UUID userId) {
        KycProfileEntity profile = profileHelper.getOrCreateProfile(userId);
        List<DocumentEntity> documents = documentRepository.findByKycProfileId(profile.getId());
        return kycMapper.mapToDto(profile, documents);
    }

    @Override
    @Transactional
    public KycProfileDto submitKyc(UUID userId, SubmitKycRequest request) {
        KycProfileEntity profile = profileHelper.findProfileOrThrow(userId);

        if (request.residentialAddress() != null) profile.setResidentialAddress(request.residentialAddress());
        if (request.city() != null) profile.setCity(request.city());
        if (request.state() != null) profile.setState(request.state());
        if (request.postalCode() != null) profile.setPostalCode(request.postalCode());
        if (request.country() != null) profile.setCountry(request.country());
        if (request.nationality() != null) profile.setNationality(request.nationality());
        if (request.idNumber() != null) profile.setIdNumber(request.idNumber());
        if (request.taxId() != null) profile.setTaxId(request.taxId());

        recordFundsAndWealth(
                userId,
                request.sofType(),
                request.annualIncome(),
                request.employerName(),
                request.occupation(),
                request.notes(),
                request.sowType(),
                request.estimatedNetWorth(),
                request.wealthDescription()
        );

        profile.setStatus(KycStatus.IN_REVIEW);
        KycProfileEntity updated = kycProfileRepository.save(profile);

        eventProducer.publishKycPlatformEvent(
                "KYC_SUBMITTED",
                userId,
                Map.of("status", updated.getStatus().name())
        );

        List<DocumentEntity> documents = documentRepository.findByKycProfileId(profile.getId());
        return kycMapper.mapToDto(updated, documents);
    }

    @Override
    @Transactional
    public DocumentDto uploadDocument(UUID userId, DocumentType documentType, MultipartFile file) {
        KycProfileEntity profile = profileHelper.getOrCreateProfile(userId);
        String documentUrl = storageService.uploadFile(file);

        DocumentEntity doc = new DocumentEntity();
        doc.setKycProfileId(profile.getId());
        doc.setDocumentType(documentType);
        doc.setDocumentUrl(documentUrl);

        DocumentEntity saved = documentRepository.save(doc);
        return new DocumentDto(saved.getId(), saved.getDocumentType(), saved.getDocumentUrl(), saved.getUploadedAt());
    }

    @Override
    @Transactional
    public KycProfileDto adminReview(UUID userId, AdminReviewRequest request) {
        return kycProviderService.processAdminReview(userId, request);
    }

    @Override
    @Transactional
    public EnterpriseKycProfileDto startKyc(UUID userId, KycStartRequest request) {
        KycProfileEntity profile = profileHelper.getOrCreateProfile(userId);
        profile.setKycLevel(request.targetLevel());
        if (request.targetTier() != null) {
            profile.setCurrentTier(request.targetTier());
        }
        if (request.dueDiligenceType() != null) {
            profile.setDueDiligenceType(request.dueDiligenceType());
        }

        KycProfileEntity saved = kycProfileRepository.save(profile);
        eventProducer.publishKycPlatformEvent("KYC_STARTED", userId, Map.of(
                "level", saved.getKycLevel().name(),
                "tier", saved.getCurrentTier().name()
        ));

        return kycMapper.mapToEnterpriseDto(saved);
    }

    @Override
    @Transactional
    public EnterpriseKycProfileDto submitEnterpriseKyc(UUID userId, KycSubmitDtoRequest request) {
        KycProfileEntity profile = profileHelper.getOrCreateProfile(userId);
        applyEnterpriseFields(profile, request);

        recordFundsAndWealth(
                userId,
                request.sofType(),
                request.annualIncome(),
                request.employerName(),
                request.occupation(),
                request.notes(),
                request.sowType(),
                request.estimatedNetWorth(),
                request.wealthDescription()
        );

        ExplainableDecisionDto decision = evaluateCustomerKyc(
                userId,
                profile.getCountry(),
                "CRYPTO_SPOT",
                "WEB",
                false,
                BigDecimal.ZERO
        );

        applyEnterpriseDecision(profile, decision);

        KycProfileEntity updated = kycProfileRepository.save(profile);
        eventProducer.publishKycPlatformEvent("KYC_EVALUATED", userId, Map.of(
                "decision", decision.decision().name(),
                "riskScore", decision.riskScore(),
                "trustScore", decision.trustScore()
        ));

        return kycMapper.mapToEnterpriseDto(updated);
    }

    @Override
    @Transactional
    public EnterpriseKycProfileDto approveKyc(UUID userId, KycApprovalRequest request) {
        KycProfileEntity profile = profileHelper.findProfileOrThrow(userId);

        profile.setStatus(KycStatus.VERIFIED);
        profile.setApprovedBy(request.adminId());
        profile.setApprovedAt(Instant.now());
        profile.setDecisionNotes(request.notes());
        profile.setReviewRequired(false);
        profile.setRejectionReason(null);

        if (request.approvedTier() != null) {
            profile.setCurrentTier(request.approvedTier());
        } else {
            profile.setCurrentTier(calculateTierForLevel(profile.getKycLevel()));
        }

        if (request.approvedLevel() != null) {
            profile.setKycLevel(request.approvedLevel());
        }

        profile.setNextReKycDate(calculateNextReKycDate(profile.getRiskBand()));

        KycProfileEntity saved = kycProfileRepository.save(profile);
        eventProducer.publishKycPlatformEvent("KYC_APPROVED", userId, Map.of(
                "approvedBy", request.adminId(),
                "tier", saved.getCurrentTier().name(),
                "userId", userId.toString()
        ));

        return kycMapper.mapToEnterpriseDto(saved);
    }

    @Override
    @Transactional
    public EnterpriseKycProfileDto rejectKyc(UUID userId, KycRejectionRequest request) {
        KycProfileEntity profile = profileHelper.findProfileOrThrow(userId);

        profile.setStatus(KycStatus.REJECTED);
        profile.setRejectionReason(request.rejectionReason());
        profile.setDecisionNotes(request.rejectionCode());
        profile.setCurrentTier(KycTier.TIER_0_UNVERIFIED);
        profile.setReviewRequired(false);

        KycProfileEntity saved = kycProfileRepository.save(profile);
        eventProducer.publishKycPlatformEvent("KYC_REJECTED", userId, Map.of(
                "rejectedBy", request.adminId(),
                "reason", request.rejectionReason(),
                "userId", userId.toString()
        ));

        return kycMapper.mapToEnterpriseDto(saved);
    }

    @Override
    @Transactional
    public EnterpriseKycProfileDto reviewKyc(UUID userId, KycReviewDtoRequest request) {
        KycProfileEntity profile = profileHelper.findProfileOrThrow(userId);

        profile.setStatus(request.triggerReKyc() ? KycStatus.RE_KYC_REQUIRED : KycStatus.IN_REVIEW);
        profile.setReviewRequired(true);
        profile.setDecisionNotes(request.reviewNotes());
        if (request.targetDueDiligenceType() != null) {
            profile.setDueDiligenceType(request.targetDueDiligenceType());
        }

        KycProfileEntity saved = kycProfileRepository.save(profile);
        eventProducer.publishKycPlatformEvent("KYC_REVIEW_TRIGGERED", userId, Map.of(
                "reviewedBy", request.adminId(),
                "status", saved.getStatus().name()
        ));

        return kycMapper.mapToEnterpriseDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public EnterpriseKycProfileDto getEnterpriseKycStatus(UUID userId) {
        KycProfileEntity profile = profileHelper.getOrCreateProfile(userId);
        return kycMapper.mapToEnterpriseDto(profile);
    }

    @Override
    @Transactional
    public ExplainableDecisionDto evaluateCustomerKyc(
            UUID userId,
            String countryCode,
            String productType,
            String channel,
            boolean isTorOrVpn,
            BigDecimal ownershipPercentage
    ) {
        return evaluationCoordinator.evaluateCustomerKyc(
                userId, countryCode, productType, channel, isTorOrVpn, ownershipPercentage
        );
    }

    @Override
    @Transactional(readOnly = true)
    public RealKycOverviewDto getRealKycOverview(UUID userId) {
        return tierOnboardingHelper.getRealKycOverview(userId);
    }

    @Override
    @Transactional
    public RealKycOverviewDto submitTier1(UUID userId, RealTier1SubmissionRequest request) {
        return tierOnboardingHelper.submitTier1(userId, request);
    }

    @Override
    @Transactional
    public RealKycOverviewDto submitTier2(UUID userId, RealTier2SubmissionRequest request) {
        return tierOnboardingHelper.submitTier2(userId, request);
    }

    @Override
    @Transactional
    public RealKycOverviewDto submitTier3(UUID userId, RealTier3SubmissionRequest request) {
        return tierOnboardingHelper.submitTier3(userId, request);
    }

    public static KycTier calculateTierForLevel(KycLevel level) {
        return KycMapper.calculateTierForLevel(level);
    }

    public static Instant calculateNextReKycDate(RiskBand band) {
        return KycMapper.calculateNextReKycDate(band);
    }

    private void recordFundsAndWealth(
            UUID userId,
            SourceOfFundsType sofType,
            BigDecimal annualIncome,
            String employerName,
            String occupation,
            String notes,
            SourceOfWealthType sowType,
            BigDecimal estimatedNetWorth,
            String wealthDescription
    ) {
        if (sofType != null) {
            fundsWealthService.addSourceOfFunds(userId, new SourceOfFundsRequest(
                    sofType, annualIncome, "USD", employerName, occupation, notes
            ));
        }
        if (sowType != null) {
            fundsWealthService.addSourceOfWealth(userId, new SourceOfWealthRequest(
                    sowType, estimatedNetWorth, "USD", wealthDescription
            ));
        }
    }

    private void applyEnterpriseFields(KycProfileEntity profile, KycSubmitDtoRequest request) {
        if (request.firstName() != null) profile.setFirstName(request.firstName());
        if (request.lastName() != null) profile.setLastName(request.lastName());
        if (request.fullLegalName() != null) profile.setFullLegalName(request.fullLegalName());
        if (request.dateOfBirth() != null) profile.setDateOfBirth(request.dateOfBirth());
        if (request.gender() != null) profile.setGender(request.gender());
        if (request.idType() != null) profile.setIdType(request.idType());
        if (request.idDocumentNumber() != null) profile.setIdDocumentNumber(request.idDocumentNumber());
        if (request.frontImageUrl() != null) profile.setIdFrontImageUrl(request.frontImageUrl());
        if (request.backImageUrl() != null) profile.setIdBackImageUrl(request.backImageUrl());
        if (request.selfieImageUrl() != null) profile.setSelfieImageUrl(request.selfieImageUrl());
        if (request.residentialAddress() != null) profile.setResidentialAddress(request.residentialAddress());
        if (request.city() != null) profile.setCity(request.city());
        if (request.state() != null) profile.setState(request.state());
        if (request.postalCode() != null) profile.setPostalCode(request.postalCode());
        if (request.country() != null) profile.setCountry(request.country());
        if (request.nationality() != null) profile.setNationality(request.nationality());
        if (request.idNumber() != null) profile.setIdNumber(request.idNumber());
        if (request.taxId() != null) profile.setTaxId(request.taxId());
    }

    private void applyEnterpriseDecision(KycProfileEntity profile, ExplainableDecisionDto decision) {
        if (decision.decision() == KycDecisionType.AUTO_APPROVE) {
            profile.setStatus(KycStatus.VERIFIED);
            profile.setApprovedBy("AUTO_COMPLIANCE_ENGINE");
            profile.setApprovedAt(Instant.now());
            profile.setReviewRequired(false);
            profile.setCurrentTier(calculateTierForLevel(profile.getKycLevel()));
            profile.setNextReKycDate(calculateNextReKycDate(decision.riskBand()));
        } else if (decision.decision() == KycDecisionType.AUTO_REJECT) {
            profile.setStatus(KycStatus.REJECTED);
            profile.setRejectionReason(decision.decisionReasonCode());
            profile.setCurrentTier(KycTier.TIER_0_UNVERIFIED);
            profile.setReviewRequired(false);
        } else {
            profile.setStatus(KycStatus.IN_REVIEW);
            profile.setReviewRequired(true);
        }
    }
}
