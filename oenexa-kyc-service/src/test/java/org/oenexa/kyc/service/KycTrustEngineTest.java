package org.oenexa.kyc.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.KycLevel;
import org.oenexa.kyc.config.TestKafkaConfig;
import org.oenexa.kyc.entity.KycTrustAssessmentEntity;
import org.oenexa.kyc.repository.KycTrustAssessmentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestKafkaConfig.class)
@DisplayName("KycTrustEngine Test Suite - Zero Mockito")
class KycTrustEngineTest {

    @Autowired
    private KycTrustEngine trustEngine;

    @Autowired
    private KycTrustAssessmentRepository trustAssessmentRepository;

    @BeforeEach
    void setUp() {
        trustAssessmentRepository.deleteAll();
    }

    @Test
    @DisplayName("Given all KYC levels, When calculateBreadthScore is evaluated, Then correct breadth score is returned")
    void testCalculateBreadthScore() {
        assertThat(trustEngine.calculateBreadthScore(KycLevel.LEVEL_1)).isEqualTo(300);
        assertThat(trustEngine.calculateBreadthScore(KycLevel.LEVEL_2)).isEqualTo(600);
        assertThat(trustEngine.calculateBreadthScore(KycLevel.LEVEL_3)).isEqualTo(800);
        assertThat(trustEngine.calculateBreadthScore(KycLevel.LEVEL_4)).isEqualTo(900);
        assertThat(trustEngine.calculateBreadthScore(KycLevel.LEVEL_5)).isEqualTo(1000);
        assertThat(trustEngine.calculateBreadthScore(null)).isEqualTo(200);
    }

    @Test
    @DisplayName("Given customer trust parameters, When assessTrust is executed, Then trust scores are calculated and saved")
    void testAssessTrust() {
        UUID customerId = UUID.randomUUID();

        // 1. High trust scenario
        KycTrustAssessmentEntity highTrust = trustEngine.assessTrust(
                customerId, true, true, KycLevel.LEVEL_5, true
        );
        assertThat(highTrust.getId()).isNotNull();
        assertThat(highTrust.getTotalTrustScore()).isGreaterThanOrEqualTo(900);
        assertThat(highTrust.getIdentityQualityScore()).isEqualTo(950);
        assertThat(highTrust.getHistoricalComplianceScore()).isEqualTo(950);
        assertThat(highTrust.getBiometricConfidenceScore()).isEqualTo(950);

        // 2. Low trust scenario
        KycTrustAssessmentEntity lowTrust = trustEngine.assessTrust(
                customerId, false, false, KycLevel.LEVEL_1, false
        );
        assertThat(lowTrust.getTotalTrustScore()).isLessThan(500);
        assertThat(lowTrust.getIdentityQualityScore()).isEqualTo(200);
        assertThat(lowTrust.getHistoricalComplianceScore()).isEqualTo(300);
        assertThat(lowTrust.getBiometricConfidenceScore()).isEqualTo(200);
    }
}
