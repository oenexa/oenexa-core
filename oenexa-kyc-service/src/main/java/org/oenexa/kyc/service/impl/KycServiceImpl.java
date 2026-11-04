package org.oenexa.kyc.service.impl;

import org.oenexa.common.constant.KycLevel;
import org.oenexa.common.event.EventTopics;
import org.oenexa.kyc.dto.request.*;
import org.oenexa.kyc.dto.response.*;
import org.oenexa.kyc.entity.*;
import org.oenexa.kyc.kafka.producer.KycEventProducer;
import org.oenexa.kyc.repository.*;
import org.oenexa.kyc.service.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class KycServiceImpl implements KycService {

    private final KycProfileRepository kycProfileRepository;
    private final DocumentRepository documentRepository;
    private final KycProviderService kycProviderService;
    private final StorageService storageService;
    private final KycRiskEngine riskEngine;
    private final KycTrustEngine trustEngine;
    private final PepSanctionsScreeningService pepSanctionsService;
    private final ComplianceDecisionEngine decisionEngine;
    private final SourceOfFundsWealthService fundsWealthService;
    private final KycEventProducer eventProducer;
    private final SanctionsScreeningRepository sanctionsRepository;
    private final PepScreeningRepository pepRepository;
    private final KycRiskAssessmentRepository riskAssessmentRepository;
    private final KycTrustAssessmentRepository trustAssessmentRepository;
    private final KycDecisionRepository decisionRepository;

    public KycServiceImpl(
            KycProfileRepository kycProfileRepository,
            DocumentRepository documentRepository,
            KycProviderService kycProviderService,
            StorageService storageService,
            KycRiskEngine riskEngine,
            KycTrustEngine trustEngine,
            PepSanctionsScreeningService pepSanctionsService,
            ComplianceDecisionEngine decisionEngine,
            SourceOfFundsWealthService fundsWealthService,
            KycEventProducer eventProducer,
            SanctionsScreeningRepository sanctionsRepository,
            PepScreeningRepository pepRepository,
            KycRiskAssessmentRepository riskAssessmentRepository,
            KycTrustAssessmentRepository trustAssessmentRepository,
            KycDecisionRepository decisionRepository
    ) {
        this.kycProfileRepository = kycProfileRepository;
        this.documentRepository = documentRepository;
        this.kycProviderService = kycProviderService;
        this.storageService = storageService;
        this.riskEngine = riskEngine;
        this.trustEngine = trustEngine;
        this.pepSanctionsService = pepSanctionsService;
        this.decisionEngine = decisionEngine;
        this.fundsWealthService = fundsWealthService;
        this.eventProducer = eventProducer;
        this.sanctionsRepository = sanctionsRepository;
        this.pepRepository = pepRepository;
        this.riskAssessmentRepository = riskAssessmentRepository;
        this.trustAssessmentRepository = trustAssessmentRepository;
        this.decisionRepository = decisionRepository;
    }

    @Override
    @Transactional
    public KycProfileDto getKycStatus(UUID userId) {
        KycProfileEntity profile = getOrCreateProfile(userId);
        List<DocumentEntity> documents = documentRepository.findByKycProfileId(profile.getId());
        return mapToDto(profile, documents);
    }

    @Override
    @Transactional
    public KycProfileDto submitKyc(UUID userId, SubmitKycRequest request) {
        KycProfileEntity profile = kycProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new RuntimeException("KYC profile not found"));

        if (request.residentialAddress() != null) {
            profile.setResidentialAddress(request.residentialAddress());
        }
        if (request.city() != null) {
            profile.setCity(request.city());
        }
        if (request.state() != null) {
            profile.setState(request.state());
        }
        if (request.postalCode() != null) {
            profile.setPostalCode(request.postalCode());
        }
        if (request.country() != null) {
            profile.setCountry(request.country());
        }
        if (request.nationality() != null) {
            profile.setNationality(request.nationality());
        }
        if (request.idNumber() != null) {
            profile.setIdNumber(request.idNumber());
        }
        if (request.taxId() != null) {
            profile.setTaxId(request.taxId());
        }

        if (request.sofType() != null) {
            fundsWealthService.addSourceOfFunds(userId, new SourceOfFundsRequest(
                    request.sofType(),
                    request.annualIncome(),
                    "USD",
                    request.employerName(),
                    request.occupation(),
                    request.notes()
            ));
        }

        if (request.sowType() != null) {
            fundsWealthService.addSourceOfWealth(userId, new SourceOfWealthRequest(
                    request.sowType(),
                    request.estimatedNetWorth(),
                    "USD",
                    request.wealthDescription()
            ));
        }

        profile.setStatus(KycStatus.IN_REVIEW);
        KycProfileEntity updated = kycProfileRepository.save(profile);

        eventProducer.publishKycPlatformEvent(
                "KYC_SUBMITTED",
                userId,
                Map.of("status", updated.getStatus().name())
        );

        List<DocumentEntity> documents = documentRepository.findByKycProfileId(profile.getId());
        return mapToDto(updated, documents);
    }

    @Override
    @Transactional
    public DocumentDto uploadDocument(UUID userId, DocumentType documentType, MultipartFile file) {
        KycProfileEntity profile = getOrCreateProfile(userId);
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
        KycProfileEntity profile = getOrCreateProfile(userId);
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

        return mapToEnterpriseDto(saved);
    }

    @Override
    @Transactional
    public EnterpriseKycProfileDto submitEnterpriseKyc(UUID userId, KycSubmitDtoRequest request) {
        KycProfileEntity profile = getOrCreateProfile(userId);

        if (request.residentialAddress() != null) {
            profile.setResidentialAddress(request.residentialAddress());
        }
        if (request.city() != null) {
            profile.setCity(request.city());
        }
        if (request.state() != null) {
            profile.setState(request.state());
        }
        if (request.postalCode() != null) {
            profile.setPostalCode(request.postalCode());
        }
        if (request.country() != null) {
            profile.setCountry(request.country());
        }
        if (request.nationality() != null) {
            profile.setNationality(request.nationality());
        }
        if (request.idNumber() != null) {
            profile.setIdNumber(request.idNumber());
        }
        if (request.taxId() != null) {
            profile.setTaxId(request.taxId());
        }

        if (request.sofType() != null) {
            fundsWealthService.addSourceOfFunds(userId, new SourceOfFundsRequest(
                    request.sofType(),
                    request.annualIncome(),
                    "USD",
                    request.employerName(),
                    request.occupation(),
                    request.notes()
            ));
        }

        if (request.sowType() != null) {
            fundsWealthService.addSourceOfWealth(userId, new SourceOfWealthRequest(
                    request.sowType(),
                    request.estimatedNetWorth(),
                    "USD",
                    request.wealthDescription()
            ));
        }

        ExplainableDecisionDto decision = evaluateCustomerKyc(
                userId,
                profile.getCountry(),
                "CRYPTO_SPOT",
                "WEB",
                false,
                0.0
        );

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

        KycProfileEntity updated = kycProfileRepository.save(profile);
        eventProducer.publishKycPlatformEvent("KYC_EVALUATED", userId, Map.of(
                "decision", decision.decision().name(),
                "riskScore", decision.riskScore(),
                "trustScore", decision.trustScore()
        ));

        return mapToEnterpriseDto(updated);
    }

    @Override
    @Transactional
    public EnterpriseKycProfileDto approveKyc(UUID userId, KycApprovalRequest request) {
        KycProfileEntity profile = kycProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new RuntimeException("KYC profile not found"));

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

        RiskBand band = profile.getRiskBand();
        profile.setNextReKycDate(calculateNextReKycDate(band));

        KycProfileEntity saved = kycProfileRepository.save(profile);
        eventProducer.publishKycPlatformEvent("KYC_APPROVED", userId, Map.of(
                "approvedBy", request.adminId(),
                "tier", saved.getCurrentTier().name()
        ));

        return mapToEnterpriseDto(saved);
    }

    @Override
    @Transactional
    public EnterpriseKycProfileDto rejectKyc(UUID userId, KycRejectionRequest request) {
        KycProfileEntity profile = kycProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new RuntimeException("KYC profile not found"));

        profile.setStatus(KycStatus.REJECTED);
        profile.setRejectionReason(request.rejectionReason());
        profile.setDecisionNotes(request.rejectionCode());
        profile.setCurrentTier(KycTier.TIER_0_UNVERIFIED);
        profile.setReviewRequired(false);

        KycProfileEntity saved = kycProfileRepository.save(profile);
        eventProducer.publishKycPlatformEvent("KYC_REJECTED", userId, Map.of(
                "rejectedBy", request.adminId(),
                "reason", request.rejectionReason()
        ));

        return mapToEnterpriseDto(saved);
    }

    @Override
    @Transactional
    public EnterpriseKycProfileDto reviewKyc(UUID userId, KycReviewDtoRequest request) {
        KycProfileEntity profile = kycProfileRepository.findByUserId(userId)
                .orElseThrow(() -> new RuntimeException("KYC profile not found"));

        if (request.triggerReKyc()) {
            profile.setStatus(KycStatus.RE_KYC_REQUIRED);
        } else {
            profile.setStatus(KycStatus.IN_REVIEW);
        }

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

        return mapToEnterpriseDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public EnterpriseKycProfileDto getEnterpriseKycStatus(UUID userId) {
        KycProfileEntity profile = getOrCreateProfile(userId);
        return mapToEnterpriseDto(profile);
    }

    @Override
    @Transactional
    public ExplainableDecisionDto evaluateCustomerKyc(
            UUID userId,
            String countryCode,
            String productType,
            String channel,
            boolean isTorOrVpn,
            double ownershipPercentage
    ) {
        KycProfileEntity profile = getOrCreateProfile(userId);
        List<DocumentEntity> docs = documentRepository.findByKycProfileId(profile.getId());
        boolean documentsVerified = !docs.isEmpty();

        String lookupName = profile.getIdNumber() != null ? profile.getIdNumber() : userId.toString();
        List<SanctionsScreeningEntity> sanctions = pepSanctionsService.screenSanctions(
                userId, lookupName, countryCode, ownershipPercentage
        );
        List<PepScreeningEntity> pep = pepSanctionsService.screenPep(
                userId, lookupName, countryCode
        );

        boolean isSanctioned = sanctions.stream().anyMatch(SanctionsScreeningEntity::isSanctioned);
        boolean isPep = pep.stream().anyMatch(PepScreeningEntity::isPep);

        KycRiskAssessmentEntity risk = riskEngine.assessRisk(
                userId, countryCode, productType, channel, isTorOrVpn, isPep, isSanctioned, 100
        );

        KycLevel level = profile.getKycLevel();
        KycTrustAssessmentEntity trust = trustEngine.assessTrust(
                userId, documentsVerified, true, level, documentsVerified
        );

        ExplainableDecisionDto decision = decisionEngine.evaluateDecision(
                userId, risk, trust, sanctions, pep, documentsVerified
        );

        profile.setRiskScore(decision.riskScore());
        profile.setRiskBand(decision.riskBand());
        profile.setTrustScore(decision.trustScore());
        kycProfileRepository.save(profile);

        return decision;
    }

    private KycProfileEntity getOrCreateProfile(UUID userId) {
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

    public static KycTier calculateTierForLevel(KycLevel level) {
        if (level == null) {
            return KycTier.TIER_0_UNVERIFIED;
        }
        return switch (level) {
            case LEVEL_1 -> KycTier.TIER_1_BASIC;
            case LEVEL_2 -> KycTier.TIER_2_VERIFIED;
            case LEVEL_3 -> KycTier.TIER_3_ENHANCED;
            case LEVEL_4, LEVEL_5 -> KycTier.TIER_4_INSTITUTIONAL;
        };
    }

    public static Instant calculateNextReKycDate(RiskBand band) {
        if (band == null) {
            return Instant.now().plus(Duration.ofDays(365));
        }
        return switch (band) {
            case LOW_RISK -> Instant.now().plus(Duration.ofDays(365));
            case MEDIUM_RISK -> Instant.now().plus(Duration.ofDays(180));
            case HIGH_RISK, PROHIBITED -> Instant.now().plus(Duration.ofDays(90));
        };
    }

    private KycProfileDto mapToDto(KycProfileEntity profile, List<DocumentEntity> documents) {
        List<DocumentDto> docDtos = documents.stream()
                .map(doc -> new DocumentDto(doc.getId(), doc.getDocumentType(), doc.getDocumentUrl(), doc.getUploadedAt()))
                .collect(Collectors.toList());

        KycTier tier = profile.getCurrentTier();

        return new KycProfileDto(
                profile.getId(),
                profile.getUserId(),
                profile.getStatus(),
                tier,
                tier.getDailyLimit(),
                tier.getMonthlyLimit(),
                profile.getRejectionReason(),
                profile.getProviderReferenceId(),
                profile.getCreatedAt(),
                profile.getUpdatedAt(),
                docDtos
        );
    }

    private EnterpriseKycProfileDto mapToEnterpriseDto(KycProfileEntity profile) {
        List<DocumentEntity> documents = documentRepository.findByKycProfileId(profile.getId());
        List<DocumentDto> docDtos = documents.stream()
                .map(doc -> new DocumentDto(doc.getId(), doc.getDocumentType(), doc.getDocumentUrl(), doc.getUploadedAt()))
                .collect(Collectors.toList());

        List<SourceOfFundsDto> sof = fundsWealthService.getSourceOfFunds(profile.getUserId());
        List<SourceOfWealthDto> sow = fundsWealthService.getSourceOfWealth(profile.getUserId());

        List<PepScreeningDto> pepDtos = pepRepository.findByCustomerId(profile.getUserId()).stream()
                .map(p -> new PepScreeningDto(
                        p.getId(), p.isPep(), p.getPepCategory(), p.getMatchedName(),
                        p.getCountry(), p.getPosition(), p.getConfidenceScore(), p.getCreatedAt()
                ))
                .collect(Collectors.toList());

        List<SanctionsScreeningDto> sanctionsDtos = sanctionsRepository.findByCustomerId(profile.getUserId()).stream()
                .map(s -> new SanctionsScreeningDto(
                        s.getId(), s.isSanctioned(), s.getListName(), s.getMatchType(),
                        s.getMatchedEntityName(), s.getMatchScore(), s.getSanctionProgram(), s.getCreatedAt()
                ))
                .collect(Collectors.toList());

        KycRiskAssessmentDto riskDto = riskAssessmentRepository.findTopByCustomerIdOrderByCreatedAtDesc(profile.getUserId())
                .map(r -> new KycRiskAssessmentDto(
                        r.getId(), r.getJurisdictionRiskScore(), r.getProductRiskScore(),
                        r.getChannelRiskScore(), r.getTransactionVelocityRiskScore(),
                        r.getAnonymityRiskScore(), r.getPepRiskScore(), r.getSanctionsRiskScore(),
                        r.getTotalRiskScore(), r.getRiskBand(), r.getCreatedAt()
                ))
                .orElse(null);

        KycTrustAssessmentDto trustDto = trustAssessmentRepository.findTopByCustomerIdOrderByCreatedAtDesc(profile.getUserId())
                .map(t -> new KycTrustAssessmentDto(
                        t.getId(), t.getIdentityQualityScore(), t.getHistoricalComplianceScore(),
                        t.getBehavioralStabilityScore(), t.getVerificationBreadthScore(),
                        t.getBiometricConfidenceScore(), t.getTotalTrustScore(), t.getCreatedAt()
                ))
                .orElse(null);

        ExplainableDecisionDto decisionDto = decisionRepository.findTopByCustomerIdOrderByCreatedAtDesc(profile.getUserId())
                .map(d -> new ExplainableDecisionDto(
                        d.getDecision(), d.getDecisionReasonCode(), d.getRiskFactorBreakdown(),
                        d.getCompliancePolicyVersion(), d.getAuditIdentifier(), d.getDecisionTimestamp(),
                        profile.getRiskScore(),
                        profile.getRiskBand(),
                        profile.getTrustScore()
                ))
                .orElse(null);

        KycTier tier = profile.getCurrentTier();

        return new EnterpriseKycProfileDto(
                profile.getId(),
                profile.getUserId(),
                profile.getStatus(),
                tier,
                profile.getKycLevel(),
                profile.getDueDiligenceType(),
                tier.getDailyLimit(),
                tier.getMonthlyLimit(),
                profile.getRiskScore(),
                profile.getRiskBand(),
                profile.getTrustScore(),
                profile.getReviewRequired(),
                profile.getRejectionReason(),
                profile.getApprovedBy(),
                profile.getApprovedAt(),
                profile.getDecisionNotes(),
                profile.getNextReKycDate(),
                profile.getResidentialAddress(),
                profile.getCity(),
                profile.getState(),
                profile.getPostalCode(),
                profile.getCountry(),
                profile.getNationality(),
                profile.getIdNumber(),
                profile.getTaxId(),
                profile.getCreatedAt(),
                profile.getUpdatedAt(),
                docDtos,
                sof,
                sow,
                pepDtos,
                sanctionsDtos,
                riskDto,
                trustDto,
                decisionDto
        );
    }
}
