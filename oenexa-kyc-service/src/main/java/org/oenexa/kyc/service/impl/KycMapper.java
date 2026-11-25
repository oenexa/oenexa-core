package org.oenexa.kyc.service.impl;

import org.oenexa.common.constant.KycLevel;
import org.oenexa.kyc.dto.response.*;
import org.oenexa.kyc.entity.*;
import org.oenexa.kyc.repository.*;
import org.oenexa.kyc.service.SourceOfFundsWealthService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Maps KYC domain entities and screening records to API response DTOs.
 */
@Component
public class KycMapper {

    private final DocumentRepository documentRepository;
    private final SourceOfFundsWealthService fundsWealthService;
    private final PepScreeningRepository pepRepository;
    private final SanctionsScreeningRepository sanctionsRepository;
    private final KycRiskAssessmentRepository riskAssessmentRepository;
    private final KycTrustAssessmentRepository trustAssessmentRepository;
    private final KycDecisionRepository decisionRepository;

    public KycMapper(
            DocumentRepository documentRepository,
            SourceOfFundsWealthService fundsWealthService,
            PepScreeningRepository pepRepository,
            SanctionsScreeningRepository sanctionsRepository,
            KycRiskAssessmentRepository riskAssessmentRepository,
            KycTrustAssessmentRepository trustAssessmentRepository,
            KycDecisionRepository decisionRepository
    ) {
        this.documentRepository = documentRepository;
        this.fundsWealthService = fundsWealthService;
        this.pepRepository = pepRepository;
        this.sanctionsRepository = sanctionsRepository;
        this.riskAssessmentRepository = riskAssessmentRepository;
        this.trustAssessmentRepository = trustAssessmentRepository;
        this.decisionRepository = decisionRepository;
    }

    public DocumentType mapDocumentType(String idType) {
        if (idType == null) {
            return DocumentType.PASSPORT;
        }
        String upper = idType.toUpperCase(Locale.ROOT);
        if (upper.contains("PASS")) {
            return DocumentType.PASSPORT;
        }
        if (upper.contains("DRIV")) {
            return DocumentType.DRIVERS_LICENSE;
        }
        if (upper.contains("ADDR") || upper.contains("BILL")) {
            return DocumentType.PROOF_OF_ADDRESS;
        }
        return DocumentType.NATIONAL_ID;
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

    public List<DocumentDto> mapDocuments(List<DocumentEntity> documents) {
        return documents.stream()
                .map(doc -> new DocumentDto(doc.getId(), doc.getDocumentType(), doc.getDocumentUrl(), doc.getUploadedAt()))
                .collect(Collectors.toList());
    }

    public KycProfileDto mapToDto(KycProfileEntity profile, List<DocumentEntity> documents) {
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
                mapDocuments(documents)
        );
    }

    public RealKycOverviewDto mapToRealOverview(KycProfileEntity profile) {
        KycTier tier = profile.getCurrentTier() != null ? profile.getCurrentTier() : KycTier.TIER_0_UNVERIFIED;
        boolean tier1Done = profile.getFirstName() != null && profile.getIdNumber() != null;
        boolean tier2Done = tier.ordinal() >= KycTier.TIER_2_VERIFIED.ordinal();
        boolean tier3Done = tier.ordinal() >= KycTier.TIER_3_ENHANCED.ordinal();
        boolean tier4Done = tier.ordinal() >= KycTier.TIER_4_INSTITUTIONAL.ordinal();

        BigDecimal daily = tier.getDailyLimit();
        BigDecimal monthly = tier.getMonthlyLimit();

        return new RealKycOverviewDto(
                profile.getUserId(),
                profile.getStatus(),
                tier,
                profile.getKycLevel(),
                profile.getDueDiligenceType(),
                daily,
                monthly,
                daily,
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

    public EnterpriseKycProfileDto mapToEnterpriseDto(KycProfileEntity profile) {
        List<DocumentDto> docDtos = mapDocuments(documentRepository.findByKycProfileId(profile.getId()));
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
