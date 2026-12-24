package org.oenexa.kyc.service;

import org.oenexa.kyc.dto.response.ExplainableDecisionDto;
import org.oenexa.kyc.entity.*;
import org.oenexa.kyc.repository.KycDecisionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class ComplianceDecisionEngine {

    public static final String COMPLIANCE_POLICY_VERSION = "OENEXA-AML-2026.4";

    @Value("${oenexa.kyc.compliance.policy-version:" + COMPLIANCE_POLICY_VERSION + "}")
    private String policyVersion = COMPLIANCE_POLICY_VERSION;

    @Value("${oenexa.kyc.compliance.min-auto-approve-trust:700}")
    private int minAutoApproveTrustScore = 700;

    private final KycDecisionRepository decisionRepository;

    public ComplianceDecisionEngine(KycDecisionRepository decisionRepository) {
        this.decisionRepository = decisionRepository;
    }

    @Transactional
    public ExplainableDecisionDto evaluateDecision(
            UUID customerId,
            KycRiskAssessmentEntity risk,
            KycTrustAssessmentEntity trust,
            List<SanctionsScreeningEntity> sanctionsHits,
            List<PepScreeningEntity> pepHits,
            boolean documentsVerified
    ) {
        boolean hasSanctionsHit = sanctionsHits.stream().anyMatch(SanctionsScreeningEntity::isSanctioned);
        boolean hasPepHit = pepHits.stream().anyMatch(PepScreeningEntity::isPep);
        int totalRisk = risk.getTotalRiskScore();
        int totalTrust = trust.getTotalTrustScore();

        KycDecisionType decision;
        String reasonCode;

        if (hasSanctionsHit) {
            decision = KycDecisionType.AUTO_REJECT;
            reasonCode = "SANCTIONS_REGULATORY_PROHIBITION";
        } else if (risk.getRiskBand() == RiskBand.PROHIBITED) {
            decision = KycDecisionType.AUTO_REJECT;
            reasonCode = "UNACCEPTABLE_RISK_PROHIBITION";
        } else if (hasPepHit) {
            decision = KycDecisionType.MANUAL_REVIEW;
            reasonCode = "PEP_ENHANCED_DUE_DILIGENCE_REQUIRED";
        } else if (risk.getRiskBand() == RiskBand.MEDIUM_RISK || risk.getRiskBand() == RiskBand.HIGH_RISK) {
            decision = KycDecisionType.MANUAL_REVIEW;
            reasonCode = "ELEVATED_RISK_MANUAL_REVIEW_REQUIRED";
        } else if (!documentsVerified) {
            decision = KycDecisionType.MANUAL_REVIEW;
            reasonCode = "DOCUMENTATION_VERIFICATION_PENDING";
        } else if (totalTrust < minAutoApproveTrustScore) {
            decision = KycDecisionType.MANUAL_REVIEW;
            reasonCode = "INSUFFICIENT_TRUST_SCORE_REVIEW_REQUIRED";
        } else {
            decision = KycDecisionType.AUTO_APPROVE;
            reasonCode = "LOW_RISK_HIGH_TRUST_AUTOMATED_CLEARANCE";
        }

        String breakdown = String.format(
                "Risk[Total=%d, Band=%s, Jurisdiction=%d, Product=%d, Channel=%d, Velocity=%d, Anonymity=%d, PEP=%d, Sanctions=%d] | Trust[Total=%d, Quality=%d, Compliance=%d, Stability=%d, Breadth=%d, Biometric=%d]",
                totalRisk, risk.getRiskBand(), risk.getJurisdictionRiskScore(), risk.getProductRiskScore(),
                risk.getChannelRiskScore(), risk.getTransactionVelocityRiskScore(), risk.getAnonymityRiskScore(),
                risk.getPepRiskScore(), risk.getSanctionsRiskScore(),
                totalTrust, trust.getIdentityQualityScore(), trust.getHistoricalComplianceScore(),
                trust.getBehavioralStabilityScore(), trust.getVerificationBreadthScore(), trust.getBiometricConfidenceScore()
        );

        Instant timestamp = Instant.now();
        String auditId = "AUDIT-DECISION-" + UUID.randomUUID();

        KycDecisionEntity entity = new KycDecisionEntity();
        entity.setCustomerId(customerId);
        entity.setDecision(decision);
        entity.setDecisionReasonCode(reasonCode);
        entity.setRiskFactorBreakdown(breakdown);
        entity.setCompliancePolicyVersion(policyVersion);
        entity.setAuditIdentifier(auditId);
        entity.setDecisionTimestamp(timestamp);

        decisionRepository.save(entity);

        return new ExplainableDecisionDto(
                decision,
                reasonCode,
                breakdown,
                policyVersion,
                auditId,
                timestamp,
                totalRisk,
                risk.getRiskBand(),
                totalTrust
        );
    }
}
