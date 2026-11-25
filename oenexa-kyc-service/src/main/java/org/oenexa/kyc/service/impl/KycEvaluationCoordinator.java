package org.oenexa.kyc.service.impl;

import org.oenexa.common.constant.KycLevel;
import org.oenexa.kyc.dto.response.ExplainableDecisionDto;
import org.oenexa.kyc.entity.DocumentEntity;
import org.oenexa.kyc.entity.KycProfileEntity;
import org.oenexa.kyc.entity.KycRiskAssessmentEntity;
import org.oenexa.kyc.entity.KycTrustAssessmentEntity;
import org.oenexa.kyc.entity.PepScreeningEntity;
import org.oenexa.kyc.entity.SanctionsScreeningEntity;
import org.oenexa.kyc.repository.DocumentRepository;
import org.oenexa.kyc.repository.KycProfileRepository;
import org.oenexa.kyc.service.ComplianceDecisionEngine;
import org.oenexa.kyc.service.KycRiskEngine;
import org.oenexa.kyc.service.KycTrustEngine;
import org.oenexa.kyc.service.PepSanctionsScreeningService;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Coordinates PEP/sanctions screening, risk/trust scoring, and compliance decisioning.
 */
@Component
public class KycEvaluationCoordinator {

    private final KycProfileHelper profileHelper;
    private final KycProfileRepository kycProfileRepository;
    private final DocumentRepository documentRepository;
    private final PepSanctionsScreeningService pepSanctionsService;
    private final KycRiskEngine riskEngine;
    private final KycTrustEngine trustEngine;
    private final ComplianceDecisionEngine decisionEngine;

    public KycEvaluationCoordinator(
            KycProfileHelper profileHelper,
            KycProfileRepository kycProfileRepository,
            DocumentRepository documentRepository,
            PepSanctionsScreeningService pepSanctionsService,
            KycRiskEngine riskEngine,
            KycTrustEngine trustEngine,
            ComplianceDecisionEngine decisionEngine
    ) {
        this.profileHelper = profileHelper;
        this.kycProfileRepository = kycProfileRepository;
        this.documentRepository = documentRepository;
        this.pepSanctionsService = pepSanctionsService;
        this.riskEngine = riskEngine;
        this.trustEngine = trustEngine;
        this.decisionEngine = decisionEngine;
    }

    public ExplainableDecisionDto evaluateCustomerKyc(
            UUID userId,
            String countryCode,
            String productType,
            String channel,
            boolean isTorOrVpn,
            BigDecimal ownershipPercentage
    ) {
        KycProfileEntity profile = profileHelper.getOrCreateProfile(userId);
        List<DocumentEntity> docs = documentRepository.findByKycProfileId(profile.getId());
        boolean documentsVerified = !docs.isEmpty() || profile.getIdDocumentNumber() != null;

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
        boolean biometricPassed = Boolean.TRUE.equals(profile.getAntiSpoofingPassed()) || documentsVerified;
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
}
