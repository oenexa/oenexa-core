package org.oenexa.kyc.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.PepCategory;
import org.oenexa.common.constant.SanctionsMatchType;
import org.oenexa.kyc.config.TestKafkaConfig;
import org.oenexa.kyc.dto.response.ExplainableDecisionDto;
import org.oenexa.kyc.entity.*;
import org.oenexa.kyc.repository.KycDecisionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestKafkaConfig.class)
@DisplayName("ComplianceDecisionEngine Test Suite - Zero Mockito")
class ComplianceDecisionEngineTest {

    @Autowired
    private ComplianceDecisionEngine decisionEngine;

    @Autowired
    private KycDecisionRepository decisionRepository;

    private UUID customerId;

    @BeforeEach
    void setUp() {
        decisionRepository.deleteAll();
        customerId = UUID.randomUUID();
    }

    private KycRiskAssessmentEntity createRisk(int score, RiskBand band) {
        KycRiskAssessmentEntity r = new KycRiskAssessmentEntity();
        r.setCustomerId(customerId);
        r.setTotalRiskScore(score);
        r.setRiskBand(band);
        r.setJurisdictionRiskScore(100);
        r.setProductRiskScore(100);
        r.setChannelRiskScore(100);
        r.setTransactionVelocityRiskScore(100);
        r.setAnonymityRiskScore(100);
        r.setPepRiskScore(50);
        r.setSanctionsRiskScore(0);
        return r;
    }

    private KycTrustAssessmentEntity createTrust(int score) {
        KycTrustAssessmentEntity t = new KycTrustAssessmentEntity();
        t.setCustomerId(customerId);
        t.setTotalTrustScore(score);
        t.setIdentityQualityScore(900);
        t.setHistoricalComplianceScore(900);
        t.setBehavioralStabilityScore(900);
        t.setVerificationBreadthScore(800);
        t.setBiometricConfidenceScore(900);
        return t;
    }

    @Test
    @DisplayName("Given sanctions hit, When evaluateDecision is invoked, Then AUTO_REJECT with sanctions prohibition")
    void testEvaluateDecision_SanctionsHit() {
        SanctionsScreeningEntity hit = new SanctionsScreeningEntity();
        hit.setCustomerId(customerId);
        hit.setSanctioned(true);
        hit.setListName("OFAC");
        hit.setMatchType(SanctionsMatchType.EXACT_MATCH);

        ExplainableDecisionDto decision = decisionEngine.evaluateDecision(
                customerId,
                createRisk(100, RiskBand.LOW_RISK),
                createTrust(850),
                List.of(hit),
                Collections.emptyList(),
                true
        );

        assertThat(decision.decision()).isEqualTo(KycDecisionType.AUTO_REJECT);
        assertThat(decision.decisionReasonCode()).isEqualTo("SANCTIONS_REGULATORY_PROHIBITION");
    }

    @Test
    @DisplayName("Given prohibited risk band, When evaluateDecision is invoked, Then AUTO_REJECT with unacceptable risk")
    void testEvaluateDecision_ProhibitedRisk() {
        ExplainableDecisionDto decision = decisionEngine.evaluateDecision(
                customerId,
                createRisk(900, RiskBand.PROHIBITED),
                createTrust(850),
                Collections.emptyList(),
                Collections.emptyList(),
                true
        );

        assertThat(decision.decision()).isEqualTo(KycDecisionType.AUTO_REJECT);
        assertThat(decision.decisionReasonCode()).isEqualTo("UNACCEPTABLE_RISK_PROHIBITION");
    }

    @Test
    @DisplayName("Given PEP hit, When evaluateDecision is invoked, Then MANUAL_REVIEW with PEP EDD required")
    void testEvaluateDecision_PepHit() {
        PepScreeningEntity pep = new PepScreeningEntity();
        pep.setCustomerId(customerId);
        pep.setPep(true);
        pep.setPepCategory(PepCategory.SENIOR_POLITICIANS);

        ExplainableDecisionDto decision = decisionEngine.evaluateDecision(
                customerId,
                createRisk(150, RiskBand.LOW_RISK),
                createTrust(850),
                Collections.emptyList(),
                List.of(pep),
                true
        );

        assertThat(decision.decision()).isEqualTo(KycDecisionType.MANUAL_REVIEW);
        assertThat(decision.decisionReasonCode()).isEqualTo("PEP_ENHANCED_DUE_DILIGENCE_REQUIRED");
    }

    @Test
    @DisplayName("Given medium or high risk band, When evaluateDecision is invoked, Then MANUAL_REVIEW with elevated risk")
    void testEvaluateDecision_MediumAndHighRisk() {
        // Medium risk
        ExplainableDecisionDto med = decisionEngine.evaluateDecision(
                customerId,
                createRisk(400, RiskBand.MEDIUM_RISK),
                createTrust(850),
                Collections.emptyList(),
                Collections.emptyList(),
                true
        );
        assertThat(med.decision()).isEqualTo(KycDecisionType.MANUAL_REVIEW);
        assertThat(med.decisionReasonCode()).isEqualTo("ELEVATED_RISK_MANUAL_REVIEW_REQUIRED");

        // High risk
        ExplainableDecisionDto high = decisionEngine.evaluateDecision(
                customerId,
                createRisk(750, RiskBand.HIGH_RISK),
                createTrust(850),
                Collections.emptyList(),
                Collections.emptyList(),
                true
        );
        assertThat(high.decision()).isEqualTo(KycDecisionType.MANUAL_REVIEW);
        assertThat(high.decisionReasonCode()).isEqualTo("ELEVATED_RISK_MANUAL_REVIEW_REQUIRED");
    }

    @Test
    @DisplayName("Given unverified documents, When evaluateDecision is invoked, Then MANUAL_REVIEW with documentation pending")
    void testEvaluateDecision_UnverifiedDocuments() {
        ExplainableDecisionDto decision = decisionEngine.evaluateDecision(
                customerId,
                createRisk(100, RiskBand.LOW_RISK),
                createTrust(850),
                Collections.emptyList(),
                Collections.emptyList(),
                false
        );

        assertThat(decision.decision()).isEqualTo(KycDecisionType.MANUAL_REVIEW);
        assertThat(decision.decisionReasonCode()).isEqualTo("DOCUMENTATION_VERIFICATION_PENDING");
    }

    @Test
    @DisplayName("Given insufficient trust score, When evaluateDecision is invoked, Then MANUAL_REVIEW with insufficient trust")
    void testEvaluateDecision_LowTrust() {
        ExplainableDecisionDto decision = decisionEngine.evaluateDecision(
                customerId,
                createRisk(100, RiskBand.LOW_RISK),
                createTrust(650),
                Collections.emptyList(),
                Collections.emptyList(),
                true
        );

        assertThat(decision.decision()).isEqualTo(KycDecisionType.MANUAL_REVIEW);
        assertThat(decision.decisionReasonCode()).isEqualTo("INSUFFICIENT_TRUST_SCORE_REVIEW_REQUIRED");
    }

    @Test
    @DisplayName("Given low risk, high trust, clean records, and verified docs, When evaluateDecision is invoked, Then AUTO_APPROVE")
    void testEvaluateDecision_AutoApprove() {
        ExplainableDecisionDto decision = decisionEngine.evaluateDecision(
                customerId,
                createRisk(100, RiskBand.LOW_RISK),
                createTrust(850),
                Collections.emptyList(),
                Collections.emptyList(),
                true
        );

        assertThat(decision.decision()).isEqualTo(KycDecisionType.AUTO_APPROVE);
        assertThat(decision.decisionReasonCode()).isEqualTo("LOW_RISK_HIGH_TRUST_AUTOMATED_CLEARANCE");
        assertThat(decision.riskFactorBreakdown()).contains("Risk[Total=100");
        assertThat(decision.compliancePolicyVersion()).isEqualTo(ComplianceDecisionEngine.COMPLIANCE_POLICY_VERSION);
    }
}
