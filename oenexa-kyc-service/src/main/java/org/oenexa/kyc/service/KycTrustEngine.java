package org.oenexa.kyc.service;

import org.oenexa.common.constant.KycLevel;
import org.oenexa.kyc.entity.KycTrustAssessmentEntity;
import org.oenexa.kyc.repository.KycTrustAssessmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class KycTrustEngine {

    private final KycTrustAssessmentRepository trustAssessmentRepository;

    public KycTrustEngine(KycTrustAssessmentRepository trustAssessmentRepository) {
        this.trustAssessmentRepository = trustAssessmentRepository;
    }

    @Transactional
    public KycTrustAssessmentEntity assessTrust(
            UUID customerId,
            boolean documentsVerified,
            boolean cleanHistory,
            KycLevel kycLevel,
            boolean biometricPassed
    ) {
        int identityQuality = documentsVerified ? 950 : 200;
        int compliance = cleanHistory ? 950 : 300;
        int behavioralStability = 850;
        int breadth = calculateBreadthScore(kycLevel);
        int biometricConfidence = biometricPassed ? 950 : 200;

        double weightedTotal = (identityQuality * 0.25)
                + (compliance * 0.20)
                + (behavioralStability * 0.15)
                + (breadth * 0.20)
                + (biometricConfidence * 0.20);

        int totalScore = (int) Math.round(Math.min(1000.0, Math.max(0.0, weightedTotal)));

        KycTrustAssessmentEntity assessment = new KycTrustAssessmentEntity();
        assessment.setCustomerId(customerId);
        assessment.setIdentityQualityScore(identityQuality);
        assessment.setHistoricalComplianceScore(compliance);
        assessment.setBehavioralStabilityScore(behavioralStability);
        assessment.setVerificationBreadthScore(breadth);
        assessment.setBiometricConfidenceScore(biometricConfidence);
        assessment.setTotalTrustScore(totalScore);

        return trustAssessmentRepository.save(assessment);
    }

    public int calculateBreadthScore(KycLevel level) {
        if (level == null) {
            return 200;
        }
        return switch (level) {
            case LEVEL_1 -> 300;
            case LEVEL_2 -> 600;
            case LEVEL_3 -> 800;
            case LEVEL_4 -> 900;
            case LEVEL_5 -> 1000;
        };
    }
}
