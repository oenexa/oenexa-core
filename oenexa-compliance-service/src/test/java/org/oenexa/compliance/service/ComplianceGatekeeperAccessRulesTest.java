package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.BlockchainRiskCategory;
import org.oenexa.common.constant.ComplianceCaseStatus;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.constant.KycVerificationLevel;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.common.dto.ComplianceEvaluationResult;
import org.oenexa.common.exception.ComplianceViolationException;
import org.oenexa.compliance.dto.BlockchainScreeningResponse;
import org.oenexa.compliance.dto.GoldenRuleEvaluationRequest;
import org.oenexa.compliance.dto.TrustScoreResponse;
import org.oenexa.compliance.entity.AmlAlertEntity;
import org.oenexa.compliance.entity.ComplianceCaseEntity;
import org.oenexa.compliance.entity.DeviceIntelligenceEntity;
import org.oenexa.compliance.entity.FraudAssessmentEntity;
import org.oenexa.compliance.service.fake.ComplianceTestSecretHelper;
import org.oenexa.compliance.service.fake.FakeAmlRepositories.FakeAmlAlertRepository;
import org.oenexa.compliance.service.fake.FakeBlockchainAndFraudRepositories.FakeFraudAssessmentRepository;
import org.oenexa.compliance.service.fake.FakeCaseRepositories.FakeComplianceCaseRepository;
import org.oenexa.compliance.service.fake.FakeDeviceRepositories.FakeDeviceIntelligenceRepository;
import org.oenexa.compliance.service.fake.FakeGatekeeperSupport.FakeBlockchainComplianceService;
import org.oenexa.compliance.service.fake.FakeGatekeeperSupport.FakeComplianceGatekeeperEventPublisher;
import org.oenexa.compliance.service.fake.FakeGatekeeperSupport.FakeGatekeeperEvaluationRepository;
import org.oenexa.compliance.service.fake.FakeGatekeeperSupport.FakeTrustEngineService;
import org.oenexa.compliance.service.impl.ComplianceGatekeeperServiceImpl;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ComplianceGatekeeperAccessRulesTest {

    private FakeTrustEngineService fakeTrust;
    private FakeAmlAlertRepository fakeAmlRepo;
    private FakeFraudAssessmentRepository fakeFraudRepo;
    private FakeBlockchainComplianceService fakeChain;
    private FakeDeviceIntelligenceRepository fakeDeviceRepo;
    private FakeComplianceCaseRepository fakeCaseRepo;
    private FakeGatekeeperEvaluationRepository fakeGatekeeperRepo;
    private FakeComplianceGatekeeperEventPublisher fakePublisher;
    private ComplianceGatekeeperServiceImpl gatekeeperService;

    @BeforeEach
    void setUp() {
        ComplianceTestSecretHelper.ensureTestSecret();
        fakeTrust = new FakeTrustEngineService();
        fakeAmlRepo = new FakeAmlAlertRepository();
        fakeFraudRepo = new FakeFraudAssessmentRepository();
        fakeChain = new FakeBlockchainComplianceService();
        fakeDeviceRepo = new FakeDeviceIntelligenceRepository();
        fakeCaseRepo = new FakeComplianceCaseRepository();
        fakeGatekeeperRepo = new FakeGatekeeperEvaluationRepository();
        fakePublisher = new FakeComplianceGatekeeperEventPublisher();
        gatekeeperService = new ComplianceGatekeeperServiceImpl(
                fakeTrust, fakeAmlRepo, fakeFraudRepo, fakeChain, fakeDeviceRepo,
                fakeCaseRepo, fakeGatekeeperRepo, fakePublisher
        );
    }

    @Test
    @DisplayName("Given amount > 500,000 and null correlationId, When evaluateAccess called, Then approved with L4_INSTITUTIONAL")
    void testEvaluateAccess_UltraHighAmount() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-inst", 980, TrustTier.TRUSTED, 980, 950, 20, 20, 0, 980, 980, 0, 1000, 500, "sig", LocalDateTime.now()
        );

        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "cust-inst", "TRANSFER", new BigDecimal("750000.00"), null,
                null, null, null, null
        );

        ComplianceEvaluationResult result = gatekeeperService.evaluateAccess(request);

        assertThat(result.approved()).isTrue();
        assertThat(result.kycLevel()).isEqualTo(KycVerificationLevel.L4_INSTITUTIONAL);
        assertThat(result.correlationId()).isNotBlank();
    }

    @Test
    @DisplayName("Given amount > 50,000 and <= 500,000, When evaluateAccess called, Then approved with L3_ENHANCED")
    void testEvaluateAccess_EnhancedAmount() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-enh", 900, TrustTier.TRUSTED, 900, 900, 50, 50, 0, 900, 900, 0, 900, 200, "sig", LocalDateTime.now()
        );

        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "cust-enh", "TRADING", new BigDecimal("100000.00"), "USD",
                null, null, null, "corr-enh"
        );

        ComplianceEvaluationResult result = gatekeeperService.evaluateAccess(request);

        assertThat(result.approved()).isTrue();
        assertThat(result.kycLevel()).isEqualTo(KycVerificationLevel.L3_ENHANCED);
    }

    @Test
    @DisplayName("Given restricted trust tier (< 300), When evaluateAccess called, Then ComplianceViolationException thrown")
    void testEvaluateAccess_RestrictedTrust() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-bad-trust", 200, TrustTier.RESTRICTED, 100, 100, 900, 900, 900, 100, 100, 900, 100, 10, "sig-bad", LocalDateTime.now()
        );
        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "cust-bad-trust", "WITHDRAWAL", new BigDecimal("500.00"), "USD",
                null, null, null, null
        );

        assertThatThrownBy(() -> gatekeeperService.evaluateAccess(request))
                .isInstanceOf(ComplianceViolationException.class)
                .hasMessageContaining("TRUST_TIER_RESTRICTED");
        assertThat(fakePublisher.deniedEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given high-risk trust tier with WITHDRAWAL or TRANSFER, When evaluateAccess called, Then ComplianceViolationException thrown")
    void testEvaluateAccess_HighRiskTrustWithWithdrawal() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-hr", 450, TrustTier.HIGH_RISK, 400, 400, 500, 500, 400, 400, 400, 300, 400, 50, "sig-hr", LocalDateTime.now()
        );
        GoldenRuleEvaluationRequest reqWithdraw = new GoldenRuleEvaluationRequest(
                "cust-hr", "WITHDRAWAL", new BigDecimal("500.00"), "USD", null, null, null, null
        );
        assertThatThrownBy(() -> gatekeeperService.evaluateAccess(reqWithdraw))
                .isInstanceOf(ComplianceViolationException.class)
                .hasMessageContaining("TRUST_TIER_HIGH_RISK");

        GoldenRuleEvaluationRequest reqTransfer = new GoldenRuleEvaluationRequest(
                "cust-hr", "TRANSFER", new BigDecimal("500.00"), "USD", null, null, null, null
        );
        assertThatThrownBy(() -> gatekeeperService.evaluateAccess(reqTransfer))
                .isInstanceOf(ComplianceViolationException.class)
                .hasMessageContaining("TRUST_TIER_HIGH_RISK");
    }

    @Test
    @DisplayName("Given open critical AML alert, When evaluateAccess called, Then ComplianceViolationException thrown")
    void testEvaluateAccess_OpenCriticalAml() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-aml", 800, TrustTier.LOW_RISK, 800, 800, 100, 100, 50, 800, 800, 0, 800, 100, "sig", LocalDateTime.now()
        );
        AmlAlertEntity alert = new AmlAlertEntity();
        alert.setAlertId("ALERT-CRIT");
        alert.setCustomerId("cust-aml");
        alert.setSeverity("CRITICAL");
        alert.setStatus("OPEN");
        fakeAmlRepo.save(alert);

        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "cust-aml", "DEPOSIT", new BigDecimal("2000.00"), "USD", null, null, null, null
        );

        assertThatThrownBy(() -> gatekeeperService.evaluateAccess(request))
                .isInstanceOf(ComplianceViolationException.class)
                .hasMessageContaining("OPEN_CRITICAL_AML_ALERT");
    }

    @Test
    @DisplayName("Given open high AML alert on tx > $10,000, When evaluateAccess called, Then ComplianceViolationException thrown")
    void testEvaluateAccess_OpenHighAmlOnLargeTx() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-aml-hi", 800, TrustTier.LOW_RISK, 800, 800, 100, 100, 50, 800, 800, 0, 800, 100, "sig", LocalDateTime.now()
        );
        AmlAlertEntity alert = new AmlAlertEntity();
        alert.setAlertId("ALERT-HI");
        alert.setCustomerId("cust-aml-hi");
        alert.setSeverity("HIGH");
        alert.setStatus("OPEN");
        fakeAmlRepo.save(alert);

        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "cust-aml-hi", "TRANSFER", new BigDecimal("15000.00"), "USD", null, null, null, null
        );

        assertThatThrownBy(() -> gatekeeperService.evaluateAccess(request))
                .isInstanceOf(ComplianceViolationException.class)
                .hasMessageContaining("OPEN_HIGH_AML_ALERT");
    }

    @Test
    @DisplayName("Given critical fraud assessment, When evaluateAccess called, Then ComplianceViolationException thrown")
    void testEvaluateAccess_CriticalFraud() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-fraud", 800, TrustTier.LOW_RISK, 800, 800, 100, 100, 50, 800, 800, 0, 800, 100, "sig", LocalDateTime.now()
        );
        FraudAssessmentEntity fraud = new FraudAssessmentEntity();
        fraud.setAssessmentId("FRAUD-CRIT");
        fraud.setCustomerId("cust-fraud");
        fraud.setFraudScore(850);
        fakeFraudRepo.save(fraud);

        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "cust-fraud", "TRANSFER", new BigDecimal("100.00"), "USD", null, null, null, null
        );

        assertThatThrownBy(() -> gatekeeperService.evaluateAccess(request))
                .isInstanceOf(ComplianceViolationException.class)
                .hasMessageContaining("CRITICAL_FRAUD_RISK");
    }

    @Test
    @DisplayName("Given compromised device (jailbreak/root/emulator/tor), When evaluateAccess called, Then ComplianceViolationException thrown")
    void testEvaluateAccess_CompromisedDevice() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-dev-comp", 800, TrustTier.LOW_RISK, 800, 800, 50, 50, 0, 800, 800, 0, 800, 100, "sig", LocalDateTime.now()
        );
        DeviceIntelligenceEntity dev = new DeviceIntelligenceEntity();
        dev.setDeviceId("dev-compromised");
        dev.setCustomerId("cust-dev-comp");
        dev.setRootedOrJailbroken(true);
        dev.setEmulator(true);
        dev.setTor(true);
        fakeDeviceRepo.save(dev);

        GoldenRuleEvaluationRequest req1 = new GoldenRuleEvaluationRequest(
                "cust-dev-comp", "TRADING", new BigDecimal("100.00"), "USD", null, null, "dev-compromised", null
        );
        assertThatThrownBy(() -> gatekeeperService.evaluateAccess(req1))
                .isInstanceOf(ComplianceViolationException.class)
                .hasMessageContaining("DEVICE_COMPROMISED");

        GoldenRuleEvaluationRequest req2 = new GoldenRuleEvaluationRequest(
                "cust-dev-comp", "TRADING", new BigDecimal("100.00"), "USD", null, null, "dev-unknown", null
        );
        assertThatThrownBy(() -> gatekeeperService.evaluateAccess(req2))
                .isInstanceOf(ComplianceViolationException.class)
                .hasMessageContaining("DEVICE_COMPROMISED");
    }

    @Test
    @DisplayName("Given blocked blockchain mixer address with null network, When evaluateAccess called, Then ComplianceViolationException thrown")
    void testEvaluateAccess_BlockedChainAddressNullNetwork() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-chain", 850, TrustTier.LOW_RISK, 850, 850, 50, 50, 0, 850, 850, 0, 850, 100, "sig", LocalDateTime.now()
        );
        fakeChain.response = new BlockchainScreeningResponse(
                "CHAIN-BLOCK", "0x8576acc5c05d6ce88f4e49bf65bdf0c62f91353c", "ETHEREUM", 99,
                BlockchainRiskCategory.CRITICAL, true, false, true, false, true, "MIXER", LocalDateTime.now()
        );

        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "cust-chain", "WITHDRAWAL", new BigDecimal("100.00"), "ETH",
                "0x8576acc5c05d6ce88f4e49bf65bdf0c62f91353c", null, null, null
        );

        assertThatThrownBy(() -> gatekeeperService.evaluateAccess(request))
                .isInstanceOf(ComplianceViolationException.class)
                .hasMessageContaining("SANCTIONED_OR_MIXER_BLOCKCHAIN_EXPOSURE");
    }

    @Test
    @DisplayName("Given crypto tx >= $1,000 without counterparty VASP, When evaluateAccess called, Then Travel Rule violation thrown")
    void testEvaluateAccess_TravelRuleViolation() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-tr", 850, TrustTier.LOW_RISK, 850, 850, 50, 50, 0, 850, 850, 0, 850, 100, "sig", LocalDateTime.now()
        );
        fakeChain.response = new BlockchainScreeningResponse(
                "SCR-OK", "0xcleanwallet", "ETHEREUM", 5,
                BlockchainRiskCategory.LOW, false, false, false, false, false, "CLEAN", LocalDateTime.now()
        );

        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "cust-tr", "WITHDRAWAL", new BigDecimal("2500.00"), "USDT",
                "0xcleanwallet", "ETHEREUM", null, null, "   "
        );

        assertThatThrownBy(() -> gatekeeperService.evaluateAccess(request))
                .isInstanceOf(ComplianceViolationException.class)
                .hasMessageContaining("TRAVEL_RULE_COUNTERPARTY_REQUIRED");
    }

    @Test
    @DisplayName("Given active escalated or restricted compliance case, When evaluateAccess called, Then ComplianceViolationException thrown")
    void testEvaluateAccess_RestrictedCase() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-case", 850, TrustTier.LOW_RISK, 850, 850, 50, 50, 0, 850, 850, 0, 850, 100, "sig", LocalDateTime.now()
        );
        ComplianceCaseEntity c = new ComplianceCaseEntity();
        c.setCaseId("CASE-ESC");
        c.setCustomerId("cust-case");
        c.setStatus(ComplianceCaseStatus.ESCALATED);
        fakeCaseRepo.save(c);

        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "cust-case", "TRANSFER", new BigDecimal("100.00"), "USD", null, null, null, null
        );

        assertThatThrownBy(() -> gatekeeperService.evaluateAccess(request))
                .isInstanceOf(ComplianceViolationException.class)
                .hasMessageContaining("COMPLIANCE_CASE_RESTRICTED");
    }

    @Test
    @DisplayName("Given assessAccess called on approved and rejected requests, Then results returned without throwing exception")
    void testAssessAccess_ApprovedAndRejected() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-clean2", 950, TrustTier.TRUSTED, 950, 900, 50, 50, 0, 900, 950, 0, 950, 400, "sig-clean", LocalDateTime.now()
        );
        GoldenRuleEvaluationRequest reqApp = new GoldenRuleEvaluationRequest(
                "cust-clean2", "TRADING", new BigDecimal("100.00"), "USD", null, null, null, null
        );
        ComplianceEvaluationResult resApp = gatekeeperService.assessAccess(reqApp);
        assertThat(resApp.approved()).isTrue();
        assertThat(resApp.decision()).isEqualTo(ComplianceDecision.APPROVED);

        fakeTrust.response = new TrustScoreResponse(
                "cust-bad2", 200, TrustTier.RESTRICTED, 100, 100, 900, 900, 900, 100, 100, 900, 100, 10, "sig-bad", LocalDateTime.now()
        );
        GoldenRuleEvaluationRequest reqRej = new GoldenRuleEvaluationRequest(
                "cust-bad2", "TRADING", new BigDecimal("100.00"), "USD", null, null, null, null
        );
        ComplianceEvaluationResult resRej = gatekeeperService.assessAccess(reqRej);
        assertThat(resRej.approved()).isFalse();
        assertThat(resRej.decision()).isEqualTo(ComplianceDecision.REJECTED);
        assertThat(resRej.violations()).isNotEmpty();
    }
}
