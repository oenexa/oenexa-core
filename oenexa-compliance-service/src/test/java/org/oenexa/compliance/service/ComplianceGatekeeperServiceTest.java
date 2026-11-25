package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.ComplianceCaseStatus;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.common.dto.ComplianceEvaluationResult;
import org.oenexa.compliance.dto.GoldenRuleEvaluationRequest;
import org.oenexa.compliance.dto.TrustScoreResponse;
import org.oenexa.compliance.entity.ComplianceCaseEntity;
import org.oenexa.compliance.entity.DeviceIntelligenceEntity;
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

class ComplianceGatekeeperServiceTest {

    private FakeTrustEngineService fakeTrust;
    private FakeAmlAlertRepository fakeAmlRepo;
    private FakeFraudAssessmentRepository fakeFraudRepo;
    private FakeBlockchainComplianceService fakeChain;
    private FakeDeviceIntelligenceRepository fakeDeviceRepo;
    private FakeComplianceCaseRepository fakeCaseRepo;
    private FakeGatekeeperEvaluationRepository fakeGatekeeperRepo;
    private FakeComplianceGatekeeperEventPublisher fakePublisher;
    private ComplianceGatekeeperService gatekeeperService;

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
                fakeTrust,
                fakeAmlRepo,
                fakeFraudRepo,
                fakeChain,
                fakeDeviceRepo,
                fakeCaseRepo,
                fakeGatekeeperRepo,
                fakePublisher
        );
    }

    @Test
    @DisplayName("Given trusted customer with clean AML/Fraud/Blockchain/Device, When evaluateAccess called, Then access is APPROVED under Golden Rule")
    void testEvaluateAccess_Approved() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-clean", 950, TrustTier.TRUSTED, 950, 900, 50, 50, 0, 900, 950, 0, 950, 400, "sig-clean", LocalDateTime.now()
        );
        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "cust-clean", "TRADING", new BigDecimal("1000.00"), "USD",
                "0x742d35cc6634c0532925a3b844bc454e4438f44e", "ETHEREUM", "dev-1", "corr-1", "VASP-COINBASE"
        );

        ComplianceEvaluationResult result = gatekeeperService.evaluateAccess(request);

        assertThat(result.approved()).isTrue();
        assertThat(result.decision()).isEqualTo(ComplianceDecision.APPROVED);
        assertThat(result.auditSignature()).isNotBlank();
        assertThat(result.violations()).isEmpty();
        assertThat(fakePublisher.evaluatedEvents).hasSize(1);
        assertThat(fakePublisher.permittedEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given devices with emulator or tor or clean, When assessAccess called, Then individual device branches covered")
    void testAssessAccess_DeviceEmulatorTorClean() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-dev-branch", 850, TrustTier.LOW_RISK, 850, 850, 50, 50, 0, 850, 850, 0, 850, 100, "sig", LocalDateTime.now()
        );

        DeviceIntelligenceEntity emu = new DeviceIntelligenceEntity();
        emu.setDeviceId("dev-emu");
        emu.setCustomerId("cust-dev-emu");
        emu.setRootedOrJailbroken(false);
        emu.setEmulator(true);
        emu.setTor(false);
        fakeDeviceRepo.save(emu);

        ComplianceEvaluationResult resEmu = gatekeeperService.assessAccess(
                new GoldenRuleEvaluationRequest("cust-dev-emu", "TRADING", new BigDecimal("50.00"), "USD", null, null, "dev-emu", null)
        );
        assertThat(resEmu.approved()).isFalse();
        assertThat(resEmu.violations()).anyMatch(v -> v.contains("DEVICE_COMPROMISED"));

        DeviceIntelligenceEntity tor = new DeviceIntelligenceEntity();
        tor.setDeviceId("dev-tor");
        tor.setCustomerId("cust-dev-tor");
        tor.setRootedOrJailbroken(false);
        tor.setEmulator(false);
        tor.setTor(true);
        fakeDeviceRepo.save(tor);

        ComplianceEvaluationResult resTor = gatekeeperService.assessAccess(
                new GoldenRuleEvaluationRequest("cust-dev-tor", "TRADING", new BigDecimal("50.00"), "USD", null, null, "dev-tor", null)
        );
        assertThat(resTor.approved()).isFalse();
        assertThat(resTor.violations()).anyMatch(v -> v.contains("DEVICE_COMPROMISED"));

        DeviceIntelligenceEntity cleanDev = new DeviceIntelligenceEntity();
        cleanDev.setDeviceId("dev-clean");
        cleanDev.setCustomerId("cust-dev-clean");
        cleanDev.setRootedOrJailbroken(false);
        cleanDev.setEmulator(false);
        cleanDev.setTor(false);
        fakeDeviceRepo.save(cleanDev);

        ComplianceEvaluationResult resClean = gatekeeperService.assessAccess(
                new GoldenRuleEvaluationRequest("cust-dev-clean", "TRADING", new BigDecimal("50.00"), "USD", null, null, "dev-clean", null)
        );
        assertThat(resClean.approved()).isTrue();
    }

    @Test
    @DisplayName("Given crypto transaction with wallet, When testing various amounts and counterparty VASPs, Then Travel Rule branches covered")
    void testAssessAccess_TravelRuleBranches() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-crypto-tr", 900, TrustTier.TRUSTED, 900, 900, 50, 50, 0, 900, 900, 0, 900, 200, "sig", LocalDateTime.now()
        );
        fakeChain.response = new org.oenexa.compliance.dto.BlockchainScreeningResponse(
                "SCR-OK", "0xokwallet", "ETHEREUM", 5,
                org.oenexa.common.constant.BlockchainRiskCategory.LOW, false, false, false, false, false, "CLEAN", LocalDateTime.now()
        );

        GoldenRuleEvaluationRequest reqNullAmt = new GoldenRuleEvaluationRequest(
                "cust-crypto-tr", "WITHDRAWAL", null, "ETH",
                "0xokwallet", "ETHEREUM", null, null, null
        );
        assertThat(gatekeeperService.assessAccess(reqNullAmt).approved()).isTrue();

        GoldenRuleEvaluationRequest reqSmall = new GoldenRuleEvaluationRequest(
                "cust-crypto-tr", "WITHDRAWAL", new BigDecimal("500.00"), "ETH",
                "0xokwallet", "ETHEREUM", null, null, null
        );
        assertThat(gatekeeperService.assessAccess(reqSmall).approved()).isTrue();

        GoldenRuleEvaluationRequest reqValidVasp = new GoldenRuleEvaluationRequest(
                "cust-crypto-tr", "WITHDRAWAL", new BigDecimal("2000.00"), "ETH",
                "0xokwallet", "ETHEREUM", null, null, "VASP-KRAKEN"
        );
        assertThat(gatekeeperService.assessAccess(reqValidVasp).approved()).isTrue();

        GoldenRuleEvaluationRequest reqNullVasp = new GoldenRuleEvaluationRequest(
                "cust-crypto-tr", "WITHDRAWAL", new BigDecimal("2000.00"), "ETH",
                "0xokwallet", "ETHEREUM", null, null, null
        );
        ComplianceEvaluationResult resNullVasp = gatekeeperService.assessAccess(reqNullVasp);
        assertThat(resNullVasp.approved()).isFalse();
        assertThat(resNullVasp.violations()).anyMatch(v -> v.contains("TRAVEL_RULE_COUNTERPARTY_REQUIRED"));
    }

    @Test
    @DisplayName("Given compliance cases in OPEN, DECISION (APPROVED, REJECTED, RESTRICTED), When assessAccess called, Then case branches covered")
    void testAssessAccess_ComplianceCaseBranches() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-case-test", 900, TrustTier.TRUSTED, 900, 900, 50, 50, 0, 900, 900, 0, 900, 200, "sig", LocalDateTime.now()
        );

        ComplianceCaseEntity openCase = new ComplianceCaseEntity();
        openCase.setCaseId("C-OPEN");
        openCase.setCustomerId("cust-case-open");
        openCase.setStatus(ComplianceCaseStatus.OPEN);
        fakeCaseRepo.save(openCase);

        ComplianceEvaluationResult resOpen = gatekeeperService.assessAccess(
                new GoldenRuleEvaluationRequest("cust-case-open", "TRADING", new BigDecimal("100.00"), "USD", null, null, null, null)
        );
        assertThat(resOpen.approved()).isTrue();

        ComplianceCaseEntity appCase = new ComplianceCaseEntity();
        appCase.setCaseId("C-DEC-APP");
        appCase.setCustomerId("cust-case-app");
        appCase.setStatus(ComplianceCaseStatus.DECISION);
        appCase.setDecision(ComplianceDecision.APPROVED);
        fakeCaseRepo.save(appCase);

        ComplianceEvaluationResult resApp = gatekeeperService.assessAccess(
                new GoldenRuleEvaluationRequest("cust-case-app", "TRADING", new BigDecimal("100.00"), "USD", null, null, null, null)
        );
        assertThat(resApp.approved()).isTrue();

        ComplianceCaseEntity rejCase = new ComplianceCaseEntity();
        rejCase.setCaseId("C-DEC-REJ");
        rejCase.setCustomerId("cust-case-rej");
        rejCase.setStatus(ComplianceCaseStatus.DECISION);
        rejCase.setDecision(ComplianceDecision.REJECTED);
        fakeCaseRepo.save(rejCase);

        ComplianceEvaluationResult resRej = gatekeeperService.assessAccess(
                new GoldenRuleEvaluationRequest("cust-case-rej", "TRADING", new BigDecimal("100.00"), "USD", null, null, null, null)
        );
        assertThat(resRej.approved()).isFalse();
        assertThat(resRej.violations()).anyMatch(v -> v.contains("COMPLIANCE_CASE_RESTRICTED"));

        ComplianceCaseEntity resCase = new ComplianceCaseEntity();
        resCase.setCaseId("C-DEC-REST");
        resCase.setCustomerId("cust-case-rest");
        resCase.setStatus(ComplianceCaseStatus.DECISION);
        resCase.setDecision(ComplianceDecision.RESTRICTED);
        fakeCaseRepo.save(resCase);

        ComplianceEvaluationResult resRest = gatekeeperService.assessAccess(
                new GoldenRuleEvaluationRequest("cust-case-rest", "TRADING", new BigDecimal("100.00"), "USD", null, null, null, null)
        );
        assertThat(resRest.approved()).isFalse();
        assertThat(resRest.violations()).anyMatch(v -> v.contains("COMPLIANCE_CASE_RESTRICTED"));
    }
}
