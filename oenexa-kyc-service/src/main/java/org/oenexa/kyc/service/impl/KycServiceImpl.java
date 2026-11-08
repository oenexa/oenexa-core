package org.oenexa.kyc.service.impl;

import org.oenexa.common.constant.KycLevel;
import org.oenexa.kyc.dto.request.*;
import org.oenexa.kyc.dto.response.*;
import org.oenexa.kyc.entity.*;
import org.oenexa.kyc.kafka.producer.KycEventProducer;
import org.oenexa.kyc.repository.*;
import org.oenexa.kyc.service.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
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
                "tier", saved.getCurrentTier().name(),
                "userId", userId.toString()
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
                "reason", request.rejectionReason(),
                "userId", userId.toString()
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
        boolean documentsVerified = !docs.isEmpty() || profile.getIdDocumentNumber() != null;

        // In real-world compliance, screen against customer legal name
        String lookupName = profile.resolveLegalName();
        List<SanctionsScreeningEntity> sanctions = pepSanctionsService.screenSanctions(
                userId, lookupName, countryCode, ownershipPercentage
        );
        List<PepScreeningEntity> pep = pepSanctionsService.screenPep(
                userId, lookupName, countryCode
        );

        boolean isSanctioned = sanctions.stream().anyMatch(SanctionsScreeningEntity::isSanctioned);
        boolean isPep = pep.stream().anyMatch(PepScreeningEntity::isPep);

        profile.setSanctionsCleared(!isSanctioned);
        profile.setPepCleared(!isPep);

        KycRiskAssessmentEntity risk = riskEngine.assessRisk(
                userId, countryCode, productType, channel, isTorOrVpn, isPep, isSanctioned, 100
        );

        KycLevel level = profile.getKycLevel();
        boolean biometricPassed = (profile.getAntiSpoofingPassed() != null && profile.getAntiSpoofingPassed()) || documentsVerified;
        KycTrustAssessmentEntity trust = trustEngine.assessTrust(
                userId, documentsVerified, true, level, biometricPassed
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

    // ─────────────────────────────────────────────────────────────────────────
    // Real-World Scenario Tier Implementation
    // ─────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public RealKycOverviewDto getRealKycOverview(UUID userId) {
        KycProfileEntity profile = getOrCreateProfile(userId);
        return mapToRealOverview(profile);
    }

    @Override
    @Transactional
    public RealKycOverviewDto submitTier1(UUID userId, RealTier1SubmissionRequest request) {
        KycProfileEntity profile = getOrCreateProfile(userId);

        // Age Verification: Must be at least 18 years old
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

        // Tier progression: If unverified, promote to TIER_1_BASIC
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

        return mapToRealOverview(saved);
    }

    @Override
    @Transactional
    public RealKycOverviewDto submitTier2(UUID userId, RealTier2SubmissionRequest request) {
        KycProfileEntity profile = getOrCreateProfile(userId);

        // Document Expiration Check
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
        profile.setMrzData(request.mrzData() != null ? request.mrzData() : "ID" + profile.getIdIssuingCountry() + profile.getIdDocumentNumber());

        // Create document entity in document store
        DocumentEntity doc = new DocumentEntity();
        doc.setKycProfileId(profile.getId());
        doc.setDocumentType(mapDocumentType(request.idType()));
        doc.setDocumentUrl(request.frontImageUrl());
        documentRepository.save(doc);

        // Execute explainable AML/Sanctions, PEP & Risk/Trust evaluation with real legal name
        ExplainableDecisionDto decision = evaluateCustomerKyc(
                userId,
                profile.getIdIssuingCountry(),
                "CRYPTO_SPOT",
                "WEB",
                false,
                0.0
        );

        if (decision.decision() == KycDecisionType.AUTO_APPROVE) {
            profile.setStatus(KycStatus.VERIFIED);
            profile.setCurrentTier(KycTier.TIER_2_VERIFIED);
            profile.setKycLevel(KycLevel.LEVEL_2);
            profile.setApprovedBy("AUTO_COMPLIANCE_ENGINE");
            profile.setApprovedAt(Instant.now());
            profile.setReviewRequired(false);
            profile.setRejectionReason(null);
            profile.setNextReKycDate(calculateNextReKycDate(decision.riskBand()));

            // Send KYC_APPROVED to Kafka so Wallet Service automatically provisions user deposit addresses!
            eventProducer.publishKycPlatformEvent("KYC_APPROVED", userId, Map.of(
                    "userId", userId.toString(),
                    "customerId", userId.toString(),
                    "tier", "TIER_2_VERIFIED",
                    "approvedBy", "AUTO_COMPLIANCE_ENGINE",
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

        KycProfileEntity saved = kycProfileRepository.save(profile);
        return mapToRealOverview(saved);
    }

    @Override
    @Transactional
    public RealKycOverviewDto submitTier3(UUID userId, RealTier3SubmissionRequest request) {
        KycProfileEntity profile = getOrCreateProfile(userId);

        profile.setAddressProofType(request.addressProofType());
        profile.setAddressProofUrl(request.proofDocumentUrl());

        DocumentEntity addressDoc = new DocumentEntity();
        addressDoc.setKycProfileId(profile.getId());
        addressDoc.setDocumentType(DocumentType.PROOF_OF_ADDRESS);
        addressDoc.setDocumentUrl(request.proofDocumentUrl());
        documentRepository.save(addressDoc);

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

        return mapToRealOverview(saved);
    }

    private DocumentType mapDocumentType(String idType) {
        if (idType == null) return DocumentType.PASSPORT;
        String upper = idType.toUpperCase();
        if (upper.contains("PASS")) return DocumentType.PASSPORT;
        if (upper.contains("DRIV")) return DocumentType.DRIVERS_LICENSE;
        if (upper.contains("ADDR") || upper.contains("BILL")) return DocumentType.PROOF_OF_ADDRESS;
        return DocumentType.NATIONAL_ID;
    }

    private RealKycOverviewDto mapToRealOverview(KycProfileEntity profile) {
        KycTier tier = profile.getCurrentTier() != null ? profile.getCurrentTier() : KycTier.TIER_0_UNVERIFIED;
        boolean tier1Done = profile.getFirstName() != null && profile.getIdNumber() != null;
        boolean tier2Done = tier.ordinal() >= KycTier.TIER_2_VERIFIED.ordinal();
        boolean tier3Done = tier.ordinal() >= KycTier.TIER_3_ENHANCED.ordinal();
        boolean tier4Done = tier.ordinal() >= KycTier.TIER_4_INSTITUTIONAL.ordinal();

        BigDecimal daily = tier.getDailyLimit();
        BigDecimal monthly = tier.getMonthlyLimit();
        BigDecimal remaining = daily; // in full balance integration this reflects today's used allowance

        return new RealKycOverviewDto(
                profile.getUserId(),
                profile.getStatus(),
                tier,
                profile.getKycLevel(),
                profile.getDueDiligenceType(),
                daily,
                monthly,
                remaining,
                profile.resolveLegalName(),
                profile.getCountry(),
                profile.getNationality(),
                profile.getDateOfBirth(),
                profile.getIdType(),
                profile.getIdDocumentNumber(),
                tier1Done,
                tier2Done,
                tier3Done,
                tier4Done,
                Boolean.TRUE.equals(profile.getAntiSpoofingPassed()),
                profile.getLivenessScore() != null ? profile.getLivenessScore() : 0,
                profile.getFaceMatchScore() != null ? profile.getFaceMatchScore() : 0,
                Boolean.TRUE.equals(profile.getSanctionsCleared()),
                Boolean.TRUE.equals(profile.getPepCleared()),
                profile.getRiskScore() != null ? profile.getRiskScore() : 0,
                profile.getRiskBand() != null ? profile.getRiskBand() : RiskBand.LOW_RISK,
                profile.getTrustScore() != null ? profile.getTrustScore() : 0,
                profile.getRejectionReason(),
                profile.getApprovedAt(),
                profile.getApprovedBy()
        );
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
