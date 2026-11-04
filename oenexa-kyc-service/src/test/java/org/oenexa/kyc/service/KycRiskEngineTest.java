package org.oenexa.kyc.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.kyc.entity.KycRiskAssessmentEntity;
import org.oenexa.kyc.entity.RiskBand;
import org.oenexa.kyc.repository.KycRiskAssessmentRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.oenexa.kyc.config.TestKafkaConfig;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestKafkaConfig.class)
@DisplayName("KycRiskEngine Test Suite - Zero Mockito")
class KycRiskEngineTest {

    @Autowired
    private KycRiskEngine riskEngine;

    @Autowired
    private KycRiskAssessmentRepository riskAssessmentRepository;

    @BeforeEach
    void setUp() {
        riskAssessmentRepository.deleteAll();
    }

    @Test
    @DisplayName("Given various country codes, When calculateJurisdictionRisk is called, Then correct risk score is returned")
    void testCalculateJurisdictionRisk() {
        assertThat(riskEngine.calculateJurisdictionRisk("IR")).isEqualTo(950);
        assertThat(riskEngine.calculateJurisdictionRisk("kp")).isEqualTo(950);
        assertThat(riskEngine.calculateJurisdictionRisk("MM")).isEqualTo(650);
        assertThat(riskEngine.calculateJurisdictionRisk("ye")).isEqualTo(650);
        assertThat(riskEngine.calculateJurisdictionRisk("US")).isEqualTo(100);
        assertThat(riskEngine.calculateJurisdictionRisk(null)).isEqualTo(500);
    }

    @Test
    @DisplayName("Given various product types, When calculateProductRisk is called, Then correct risk score is returned")
    void testCalculateProductRisk() {
        assertThat(riskEngine.calculateProductRisk("DERIVATIVES")).isEqualTo(600);
        assertThat(riskEngine.calculateProductRisk("futures")).isEqualTo(600);
        assertThat(riskEngine.calculateProductRisk("PRIVACY_COIN")).isEqualTo(850);
        assertThat(riskEngine.calculateProductRisk("otc")).isEqualTo(850);
        assertThat(riskEngine.calculateProductRisk("SPOT")).isEqualTo(200);
        assertThat(riskEngine.calculateProductRisk(null)).isEqualTo(250);
    }

    @Test
    @DisplayName("Given various channel types, When calculateChannelRisk is called, Then correct risk score is returned")
    void testCalculateChannelRisk() {
        assertThat(riskEngine.calculateChannelRisk("API")).isEqualTo(450);
        assertThat(riskEngine.calculateChannelRisk("BROKER")).isEqualTo(750);
        assertThat(riskEngine.calculateChannelRisk("third_party")).isEqualTo(750);
        assertThat(riskEngine.calculateChannelRisk("MOBILE")).isEqualTo(150);
        assertThat(riskEngine.calculateChannelRisk(null)).isEqualTo(200);
    }

    @Test
    @DisplayName("Given customer evaluation criteria, When assessRisk is invoked, Then weighted risk assessment is persisted")
    void testAssessRisk_ComprehensiveScenarios() {
        UUID customerId = UUID.randomUUID();

        // 1. Low risk scenario
        KycRiskAssessmentEntity lowRisk = riskEngine.assessRisk(
                customerId, "US", "SPOT", "MOBILE", false, false, false, 50
        );
        assertThat(lowRisk.getId()).isNotNull();
        assertThat(lowRisk.getTotalRiskScore()).isLessThanOrEqualTo(250);
        assertThat(lowRisk.getRiskBand()).isEqualTo(RiskBand.LOW_RISK);

        // 2. Prohibited / High risk scenario with sanctions and Tor
        KycRiskAssessmentEntity highRisk = riskEngine.assessRisk(
                customerId, "IR", "PRIVACY_COIN", "BROKER", true, true, true, 2000
        );
        assertThat(highRisk.getTotalRiskScore()).isGreaterThan(850);
        assertThat(highRisk.getRiskBand()).isEqualTo(RiskBand.PROHIBITED);
        assertThat(highRisk.getTransactionVelocityRiskScore()).isEqualTo(1000);

        // 3. Medium risk scenario
        KycRiskAssessmentEntity medRisk = riskEngine.assessRisk(
                customerId, "MM", "DERIVATIVES", "API", false, false, false, -50
        );
        assertThat(medRisk.getTransactionVelocityRiskScore()).isEqualTo(0);
        assertThat(medRisk.getRiskBand()).isIn(RiskBand.MEDIUM_RISK, RiskBand.HIGH_RISK);
    }
}
