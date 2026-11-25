package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.constant.KycVerificationLevel;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.common.dto.ComplianceEvaluationResult;
import org.oenexa.compliance.dto.GatekeeperEvaluationDto;
import org.oenexa.compliance.dto.GoldenRuleEvaluationRequest;
import org.oenexa.compliance.dto.TrustScoreResponse;
import org.oenexa.compliance.entity.AmlAlertEntity;
import org.oenexa.compliance.entity.GatekeeperEvaluationEntity;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ComplianceGatekeeperHistoryAndBranchTest {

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
    @DisplayName("Given evaluated actions, When getEvaluationsByCustomer called, Then persisted evaluations returned and mapped")
    void testGetEvaluationsByCustomer() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-hist", 900, TrustTier.TRUSTED, 900, 900, 50, 50, 0, 900, 900, 0, 900, 200, "sig", LocalDateTime.now()
        );
        GoldenRuleEvaluationRequest req = new GoldenRuleEvaluationRequest(
                "cust-hist", "TRADING", new BigDecimal("500.00"), "USD", null, null, null, null
        );
        gatekeeperService.assessAccess(req);

        List<GatekeeperEvaluationDto> history = gatekeeperService.getEvaluationsByCustomer("cust-hist");
        assertThat(history).hasSize(1);
        assertThat(history.get(0).customerId()).isEqualTo("cust-hist");
        assertThat(history.get(0).financialAction()).isEqualTo("TRADING");
        assertThat(history.get(0).decision()).isEqualTo(ComplianceDecision.APPROVED);
        assertThat(history.get(0).auditSignature()).isNotBlank();
        assertThat(history.get(0).createdAt()).isNotNull();

        GatekeeperEvaluationEntity emptyViol = new GatekeeperEvaluationEntity();
        emptyViol.setEvaluationId("EVAL-EMPTY-V");
        emptyViol.setCustomerId("cust-empty-v");
        emptyViol.setCorrelationId("c-1");
        emptyViol.setFinancialAction("DEPOSIT");
        emptyViol.setApproved(true);
        emptyViol.setDecision(ComplianceDecision.APPROVED);
        emptyViol.setTrustScore(700);
        emptyViol.setTrustTier(TrustTier.LOW_RISK);
        emptyViol.setKycLevel(KycVerificationLevel.L2_VERIFIED);
        emptyViol.setViolations(null);
        emptyViol.setAuditSignature("SIG-EMPTY");
        fakeGatekeeperRepo.save(emptyViol);

        List<GatekeeperEvaluationDto> listEmpty = gatekeeperService.getEvaluationsByCustomer("cust-empty-v");
        assertThat(listEmpty.get(0).violations()).isEmpty();

        GatekeeperEvaluationEntity popViol = new GatekeeperEvaluationEntity();
        popViol.setEvaluationId("EVAL-POP-V");
        popViol.setCustomerId("cust-pop-v");
        popViol.setCorrelationId("c-2");
        popViol.setFinancialAction("WITHDRAWAL");
        popViol.setApproved(false);
        popViol.setDecision(ComplianceDecision.REJECTED);
        popViol.setTrustScore(300);
        popViol.setTrustTier(TrustTier.RESTRICTED);
        popViol.setKycLevel(KycVerificationLevel.L2_VERIFIED);
        popViol.setViolations("VIOLATION_ONE; VIOLATION_TWO");
        popViol.setAuditSignature("SIG-POP");
        popViol.setCreatedAt(null);
        fakeGatekeeperRepo.save(popViol);

        fakeGatekeeperRepo.store.get("EVAL-POP-V").setCreatedAt(null);

        List<GatekeeperEvaluationDto> listPop = gatekeeperService.getEvaluationsByCustomer("cust-pop-v");
        assertThat(listPop.get(0).violations()).containsExactly("VIOLATION_ONE", "VIOLATION_TWO");
        assertThat(listPop.get(0).createdAt()).isNotNull();

        GatekeeperEvaluationEntity wsViol = new GatekeeperEvaluationEntity();
        wsViol.setEvaluationId("EVAL-WS-V");
        wsViol.setCustomerId("cust-ws-v");
        wsViol.setViolations("   ");
        fakeGatekeeperRepo.save(wsViol);

        List<GatekeeperEvaluationDto> listWs = gatekeeperService.getEvaluationsByCustomer("cust-ws-v");
        assertThat(listWs.get(0).violations()).isEmpty();
    }

    @Test
    @DisplayName("Given high-risk trust tier with DEPOSIT, When evaluateAccess called, Then access is allowed without high risk violation")
    void testEvaluateAccess_HighRiskTrustWithDepositAllowed() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-hr-dep", 450, TrustTier.HIGH_RISK, 400, 400, 500, 500, 400, 400, 400, 300, 400, 50, "sig-hr", LocalDateTime.now()
        );
        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "cust-hr-dep", "DEPOSIT", new BigDecimal("500.00"), "USD", null, null, null, null
        );
        ComplianceEvaluationResult result = gatekeeperService.evaluateAccess(request);
        assertThat(result.approved()).isTrue();
    }

    @Test
    @DisplayName("Given AML alerts (closed, open low, open high with small tx, open high with null amount), When assessAccess called, Then all AML branches covered")
    void testAssessAccess_AmlAlertBranches() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-aml-branches", 800, TrustTier.LOW_RISK, 800, 800, 100, 100, 50, 800, 800, 0, 800, 100, "sig", LocalDateTime.now()
        );

        AmlAlertEntity closedCrit = new AmlAlertEntity();
        closedCrit.setAlertId("ALERT-CLOSED");
        closedCrit.setCustomerId("cust-aml-branches");
        closedCrit.setSeverity("CRITICAL");
        closedCrit.setStatus("CLOSED");
        fakeAmlRepo.save(closedCrit);

        AmlAlertEntity openLow = new AmlAlertEntity();
        openLow.setAlertId("ALERT-LOW");
        openLow.setCustomerId("cust-aml-branches");
        openLow.setSeverity("LOW");
        openLow.setStatus("OPEN");
        fakeAmlRepo.save(openLow);

        GoldenRuleEvaluationRequest req1 = new GoldenRuleEvaluationRequest(
                "cust-aml-branches", "TRANSFER", new BigDecimal("15000.00"), "USD", null, null, null, null
        );
        ComplianceEvaluationResult res1 = gatekeeperService.assessAccess(req1);
        assertThat(res1.approved()).isTrue();

        AmlAlertEntity openHigh = new AmlAlertEntity();
        openHigh.setAlertId("ALERT-HIGH-2");
        openHigh.setCustomerId("cust-aml-hi-null");
        openHigh.setSeverity("HIGH");
        openHigh.setStatus("OPEN");
        fakeAmlRepo.save(openHigh);

        GoldenRuleEvaluationRequest reqNullAmt = new GoldenRuleEvaluationRequest(
                "cust-aml-hi-null", "TRADING", null, "USD", null, null, null, null
        );
        ComplianceEvaluationResult resNullAmt = gatekeeperService.assessAccess(reqNullAmt);
        assertThat(resNullAmt.approved()).isTrue();
        assertThat(resNullAmt.kycLevel()).isEqualTo(KycVerificationLevel.L2_VERIFIED);

        GoldenRuleEvaluationRequest reqSmallAmt = new GoldenRuleEvaluationRequest(
                "cust-aml-hi-null", "TRANSFER", new BigDecimal("5000.00"), "USD", null, null, null, null
        );
        ComplianceEvaluationResult resSmallAmt = gatekeeperService.assessAccess(reqSmallAmt);
        assertThat(resSmallAmt.approved()).isTrue();
    }

    @Test
    @DisplayName("Given blank deviceId or blank walletAddress, When assessAccess called, Then blank checks branch cleanly")
    void testAssessAccess_BlankDeviceIdAndWallet() {
        fakeTrust.response = new TrustScoreResponse(
                "cust-blanks", 900, TrustTier.TRUSTED, 900, 900, 50, 50, 0, 900, 900, 0, 900, 200, "sig", LocalDateTime.now()
        );

        GoldenRuleEvaluationRequest req = new GoldenRuleEvaluationRequest(
                "cust-blanks", "TRADING", new BigDecimal("50.00"), "USD",
                "   ", "ETHEREUM", "   ", "corr-blank"
        );
        ComplianceEvaluationResult result = gatekeeperService.assessAccess(req);
        assertThat(result.approved()).isTrue();
    }
}
