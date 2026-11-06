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
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.common.exception.ComplianceViolationException;
import org.oenexa.compliance.dto.BlockchainScreeningRequest;
import org.oenexa.compliance.dto.BlockchainScreeningResponse;
import org.oenexa.compliance.dto.GatekeeperEvaluationDto;
import org.oenexa.compliance.dto.GoldenRuleEvaluationRequest;
import org.oenexa.compliance.dto.OnChainTransactionEvaluationRequest;
import org.oenexa.compliance.dto.OnChainTransactionEvaluationResponse;
import org.oenexa.compliance.dto.TrustScoreRequest;
import org.oenexa.compliance.dto.TrustScoreResponse;
import org.oenexa.compliance.entity.AmlAlertEntity;
import org.oenexa.compliance.entity.ComplianceCaseEntity;
import org.oenexa.compliance.entity.DeviceIntelligenceEntity;
import org.oenexa.compliance.entity.FraudAssessmentEntity;
import org.oenexa.compliance.entity.GatekeeperEvaluationEntity;
import org.oenexa.compliance.kafka.ComplianceGatekeeperEventPublisher;
import org.oenexa.compliance.repository.GatekeeperEvaluationRepository;
import org.oenexa.compliance.service.impl.ComplianceGatekeeperServiceImpl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ComplianceGatekeeperServiceTest {

    private StubTrustEngineService stubTrust;
    private AmlMonitoringServiceTest.FakeAmlAlertRepository fakeAmlRepo;
    private FraudDetectionServiceTest.FakeFraudAssessmentRepository fakeFraudRepo;
    private StubBlockchainComplianceService stubChain;
    private DeviceIntelligenceServiceTest.FakeDeviceIntelligenceRepository fakeDeviceRepo;
    private CaseManagementServiceTest.FakeComplianceCaseRepository fakeCaseRepo;
    private FakeGatekeeperEvaluationRepository fakeGatekeeperRepo;
    private FakeComplianceGatekeeperEventPublisher fakePublisher;
    private ComplianceGatekeeperService gatekeeperService;

    @BeforeEach
    void setUp() {
        stubTrust = new StubTrustEngineService();
        fakeAmlRepo = new AmlMonitoringServiceTest.FakeAmlAlertRepository();
        fakeFraudRepo = new FraudDetectionServiceTest.FakeFraudAssessmentRepository();
        stubChain = new StubBlockchainComplianceService();
        fakeDeviceRepo = new DeviceIntelligenceServiceTest.FakeDeviceIntelligenceRepository();
        fakeCaseRepo = new CaseManagementServiceTest.FakeComplianceCaseRepository();
        fakeGatekeeperRepo = new FakeGatekeeperEvaluationRepository();
        fakePublisher = new FakeComplianceGatekeeperEventPublisher();

        gatekeeperService = new ComplianceGatekeeperServiceImpl(
                stubTrust,
                fakeAmlRepo,
                fakeFraudRepo,
                stubChain,
                fakeDeviceRepo,
                fakeCaseRepo,
                fakeGatekeeperRepo,
                fakePublisher
        );
    }

    @Test
    @DisplayName("Given trusted customer with clean AML/Fraud/Blockchain/Device, When evaluateAccess called, Then access is APPROVED under Golden Rule")
    void testEvaluateAccess_Approved() {
        stubTrust.response = new TrustScoreResponse(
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
    @DisplayName("Given amount > 500,000, null correlationId, null walletAddress, When evaluateAccess called, Then approved with L4_INSTITUTIONAL")
    void testEvaluateAccess_UltraHighAmount() {
        stubTrust.response = new TrustScoreResponse(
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
        stubTrust.response = new TrustScoreResponse(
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
        stubTrust.response = new TrustScoreResponse(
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
        stubTrust.response = new TrustScoreResponse(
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
        stubTrust.response = new TrustScoreResponse(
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
        stubTrust.response = new TrustScoreResponse(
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
        stubTrust.response = new TrustScoreResponse(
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
        stubTrust.response = new TrustScoreResponse(
                "cust-dev-comp", 800, TrustTier.LOW_RISK, 800, 800, 50, 50, 0, 800, 800, 0, 800, 100, "sig", LocalDateTime.now()
        );
        DeviceIntelligenceEntity dev = new DeviceIntelligenceEntity();
        dev.setDeviceId("dev-compromised");
        dev.setCustomerId("cust-dev-comp");
        dev.setRootedOrJailbroken(true);
        dev.setEmulator(true);
        dev.setTor(true);
        fakeDeviceRepo.save(dev);

        // Test with explicit deviceId
        GoldenRuleEvaluationRequest req1 = new GoldenRuleEvaluationRequest(
                "cust-dev-comp", "TRADING", new BigDecimal("100.00"), "USD", null, null, "dev-compromised", null
        );
        assertThatThrownBy(() -> gatekeeperService.evaluateAccess(req1))
                .isInstanceOf(ComplianceViolationException.class)
                .hasMessageContaining("DEVICE_COMPROMISED");

        // Test deviceId not found in deviceId query, falls back to customerId device lookup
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
        stubTrust.response = new TrustScoreResponse(
                "cust-chain", 850, TrustTier.LOW_RISK, 850, 850, 50, 50, 0, 850, 850, 0, 850, 100, "sig", LocalDateTime.now()
        );
        stubChain.response = new BlockchainScreeningResponse(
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
        stubTrust.response = new TrustScoreResponse(
                "cust-tr", 850, TrustTier.LOW_RISK, 850, 850, 50, 50, 0, 850, 850, 0, 850, 100, "sig", LocalDateTime.now()
        );
        stubChain.response = new BlockchainScreeningResponse(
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
        stubTrust.response = new TrustScoreResponse(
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
        // 1. Approved assess
        stubTrust.response = new TrustScoreResponse(
                "cust-clean2", 950, TrustTier.TRUSTED, 950, 900, 50, 50, 0, 900, 950, 0, 950, 400, "sig-clean", LocalDateTime.now()
        );
        GoldenRuleEvaluationRequest reqApp = new GoldenRuleEvaluationRequest(
                "cust-clean2", "TRADING", new BigDecimal("100.00"), "USD", null, null, null, null
        );
        ComplianceEvaluationResult resApp = gatekeeperService.assessAccess(reqApp);
        assertThat(resApp.approved()).isTrue();
        assertThat(resApp.decision()).isEqualTo(ComplianceDecision.APPROVED);

        // 2. Rejected assess (restricted trust)
        stubTrust.response = new TrustScoreResponse(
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

    @Test
    @DisplayName("Given evaluated actions, When getEvaluationsByCustomer called, Then persisted evaluations returned and mapped")
    void testGetEvaluationsByCustomer() {
        stubTrust.response = new TrustScoreResponse(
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

        // Also test mapping entity with blank/null violations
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

        // Also test mapping entity with populated violations and null createdAt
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

        // Ensure createdAt remains null in repo store to test the null fallback branch
        fakeGatekeeperRepo.store.get("EVAL-POP-V").setCreatedAt(null);

        List<GatekeeperEvaluationDto> listPop = gatekeeperService.getEvaluationsByCustomer("cust-pop-v");
        assertThat(listPop.get(0).violations()).containsExactly("VIOLATION_ONE", "VIOLATION_TWO");
        assertThat(listPop.get(0).createdAt()).isNotNull();

        // Also test mapping entity with whitespace violations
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
        stubTrust.response = new TrustScoreResponse(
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
        stubTrust.response = new TrustScoreResponse(
                "cust-aml-branches", 800, TrustTier.LOW_RISK, 800, 800, 100, 100, 50, 800, 800, 0, 800, 100, "sig", LocalDateTime.now()
        );

        // Closed critical alert + open low alert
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

        // 1. Transaction > 10,000 without high/critical alert -> approved
        GoldenRuleEvaluationRequest req1 = new GoldenRuleEvaluationRequest(
                "cust-aml-branches", "TRANSFER", new BigDecimal("15000.00"), "USD", null, null, null, null
        );
        ComplianceEvaluationResult res1 = gatekeeperService.assessAccess(req1);
        assertThat(res1.approved()).isTrue();

        // 2. Open high alert, but amount is null -> no high alert violation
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

        // 3. Open high alert, but amount <= 10000 -> no high alert violation
        GoldenRuleEvaluationRequest reqSmallAmt = new GoldenRuleEvaluationRequest(
                "cust-aml-hi-null", "TRANSFER", new BigDecimal("5000.00"), "USD", null, null, null, null
        );
        ComplianceEvaluationResult resSmallAmt = gatekeeperService.assessAccess(reqSmallAmt);
        assertThat(resSmallAmt.approved()).isTrue();
    }

    @Test
    @DisplayName("Given blank deviceId or blank walletAddress, When assessAccess called, Then blank checks branch cleanly")
    void testAssessAccess_BlankDeviceIdAndWallet() {
        stubTrust.response = new TrustScoreResponse(
                "cust-blanks", 900, TrustTier.TRUSTED, 900, 900, 50, 50, 0, 900, 900, 0, 900, 200, "sig", LocalDateTime.now()
        );

        GoldenRuleEvaluationRequest req = new GoldenRuleEvaluationRequest(
                "cust-blanks", "TRADING", new BigDecimal("50.00"), "USD",
                "   ", "ETHEREUM", "   ", "corr-blank"
        );
        ComplianceEvaluationResult result = gatekeeperService.assessAccess(req);
        assertThat(result.approved()).isTrue();
    }

    @Test
    @DisplayName("Given devices with emulator or tor or clean, When assessAccess called, Then individual device branches covered")
    void testAssessAccess_DeviceEmulatorTorClean() {
        stubTrust.response = new TrustScoreResponse(
                "cust-dev-branch", 850, TrustTier.LOW_RISK, 850, 850, 50, 50, 0, 850, 850, 0, 850, 100, "sig", LocalDateTime.now()
        );

        // 1. Emulator only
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

        // 2. Tor only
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

        // 3. Clean device (not rooted, not emulator, not tor)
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
        stubTrust.response = new TrustScoreResponse(
                "cust-crypto-tr", 900, TrustTier.TRUSTED, 900, 900, 50, 50, 0, 900, 900, 0, 900, 200, "sig", LocalDateTime.now()
        );
        stubChain.response = new BlockchainScreeningResponse(
                "SCR-OK", "0xokwallet", "ETHEREUM", 5,
                BlockchainRiskCategory.LOW, false, false, false, false, false, "CLEAN", LocalDateTime.now()
        );

        // 1. Amount null with wallet -> travel rule not checked
        GoldenRuleEvaluationRequest reqNullAmt = new GoldenRuleEvaluationRequest(
                "cust-crypto-tr", "WITHDRAWAL", null, "ETH",
                "0xokwallet", "ETHEREUM", null, null, null
        );
        ComplianceEvaluationResult resNullAmt = gatekeeperService.assessAccess(reqNullAmt);
        assertThat(resNullAmt.approved()).isTrue();

        // 2. Amount < 1000.00 with wallet -> travel rule not triggered
        GoldenRuleEvaluationRequest reqSmall = new GoldenRuleEvaluationRequest(
                "cust-crypto-tr", "WITHDRAWAL", new BigDecimal("500.00"), "ETH",
                "0xokwallet", "ETHEREUM", null, null, null
        );
        ComplianceEvaluationResult resSmall = gatekeeperService.assessAccess(reqSmall);
        assertThat(resSmall.approved()).isTrue();

        // 3. Amount >= 1000.00 with valid counterparty VASP -> travel rule passes
        GoldenRuleEvaluationRequest reqValidVasp = new GoldenRuleEvaluationRequest(
                "cust-crypto-tr", "WITHDRAWAL", new BigDecimal("2000.00"), "ETH",
                "0xokwallet", "ETHEREUM", null, null, "VASP-KRAKEN"
        );
        ComplianceEvaluationResult resValidVasp = gatekeeperService.assessAccess(reqValidVasp);
        assertThat(resValidVasp.approved()).isTrue();

        // 4. Amount >= 1000.00 with null counterparty VASP -> violation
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
        stubTrust.response = new TrustScoreResponse(
                "cust-case-test", 900, TrustTier.TRUSTED, 900, 900, 50, 50, 0, 900, 900, 0, 900, 200, "sig", LocalDateTime.now()
        );

        // 1. OPEN status case -> does not restrict
        ComplianceCaseEntity openCase = new ComplianceCaseEntity();
        openCase.setCaseId("C-OPEN");
        openCase.setCustomerId("cust-case-open");
        openCase.setStatus(ComplianceCaseStatus.OPEN);
        fakeCaseRepo.save(openCase);

        ComplianceEvaluationResult resOpen = gatekeeperService.assessAccess(
                new GoldenRuleEvaluationRequest("cust-case-open", "TRADING", new BigDecimal("100.00"), "USD", null, null, null, null)
        );
        assertThat(resOpen.approved()).isTrue();

        // 2. DECISION status with APPROVED decision -> does not restrict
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

        // 3. DECISION status with REJECTED decision -> restricts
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

        // 4. DECISION status with RESTRICTED decision -> restricts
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

    // Zero-Mock Stubs & Fakes

    static class StubTrustEngineService implements TrustEngineService {
        TrustScoreResponse response;

        @Override
        public TrustScoreResponse evaluateAndRecordTrust(TrustScoreRequest request) {
            return response;
        }

        @Override
        public TrustScoreResponse getTrustProfile(String customerId) {
            return response != null ? response : new TrustScoreResponse(
                    customerId, 500, TrustTier.MEDIUM_RISK, 500, 500, 100, 100, 50, 500, 500, 0, 1000, 30, "sig", LocalDateTime.now()
            );
        }

        @Override
        public TrustScoreResponse evaluateTrustDynamically(String customerId) {
            return getTrustProfile(customerId);
        }
    }

    static class StubBlockchainComplianceService implements BlockchainComplianceService {
        BlockchainScreeningResponse response;

        @Override
        public BlockchainScreeningResponse screenWallet(BlockchainScreeningRequest request) {
            if (response != null) return response;
            return new BlockchainScreeningResponse(
                    "SCR-1", request.walletAddress(), request.network(), 10,
                    BlockchainRiskCategory.LOW, false, false, false, false, false, "CLEAN", LocalDateTime.now()
            );
        }

        @Override
        public OnChainTransactionEvaluationResponse evaluateTransaction(OnChainTransactionEvaluationRequest request) {
            return new OnChainTransactionEvaluationResponse(
                    "TXEVAL-STUB", request.transactionHash(), request.network(), 10, 10, 10,
                    BlockchainRiskCategory.LOW, null, List.of(), false, null, "SIG-STUB", LocalDateTime.now()
            );
        }

        @Override
        public BlockchainScreeningResponse getScreeningByWallet(String walletAddress) {
            return screenWallet(new BlockchainScreeningRequest(walletAddress, "ETH", false, false, false));
        }
    }

    static class FakeGatekeeperEvaluationRepository implements GatekeeperEvaluationRepository {
        private final Map<String, GatekeeperEvaluationEntity> store = new ConcurrentHashMap<>();
        private final AtomicLong seq = new AtomicLong(1);

        @Override
        public Optional<GatekeeperEvaluationEntity> findByEvaluationId(String evaluationId) {
            return Optional.ofNullable(store.get(evaluationId));
        }

        @Override
        public List<GatekeeperEvaluationEntity> findByCustomerId(String customerId) {
            return store.values().stream().filter(e -> customerId.equals(e.getCustomerId())).toList();
        }

        @Override
        public List<GatekeeperEvaluationEntity> findByCustomerIdOrderByCreatedAtDesc(String customerId) {
            return findByCustomerId(customerId);
        }

        @Override
        public <S extends GatekeeperEvaluationEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId(seq.getAndIncrement());
            }
            if (entity.getCreatedAt() == null) {
                entity.setCreatedAt(LocalDateTime.now());
            }
            store.put(entity.getEvaluationId(), entity);
            return entity;
        }

        @Override public <S extends GatekeeperEvaluationEntity> List<S> saveAll(Iterable<S> entities) { throw new UnsupportedOperationException(); }
        @Override public Optional<GatekeeperEvaluationEntity> findById(Long aLong) { throw new UnsupportedOperationException(); }
        @Override public boolean existsById(Long aLong) { throw new UnsupportedOperationException(); }
        @Override public List<GatekeeperEvaluationEntity> findAll() { return new ArrayList<>(store.values()); }
        @Override public List<GatekeeperEvaluationEntity> findAllById(Iterable<Long> longs) { throw new UnsupportedOperationException(); }
        @Override public long count() { return store.size(); }
        @Override public void deleteById(Long aLong) { throw new UnsupportedOperationException(); }
        @Override public void delete(GatekeeperEvaluationEntity entity) { store.remove(entity.getEvaluationId()); }
        @Override public void deleteAllById(Iterable<? extends Long> longs) { throw new UnsupportedOperationException(); }
        @Override public void deleteAll(Iterable<? extends GatekeeperEvaluationEntity> entities) { store.clear(); }
        @Override public void deleteAll() { store.clear(); }
        @Override public void flush() {}
        @Override public <S extends GatekeeperEvaluationEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends GatekeeperEvaluationEntity> List<S> saveAllAndFlush(Iterable<S> entities) { throw new UnsupportedOperationException(); }
        @Override public void deleteAllInBatch(Iterable<GatekeeperEvaluationEntity> entities) { store.clear(); }
        @Override public void deleteAllByIdInBatch(Iterable<Long> longs) { throw new UnsupportedOperationException(); }
        @Override public void deleteAllInBatch() { store.clear(); }
        @Override public GatekeeperEvaluationEntity getOne(Long aLong) { throw new UnsupportedOperationException(); }
        @Override public GatekeeperEvaluationEntity getById(Long aLong) { throw new UnsupportedOperationException(); }
        @Override public GatekeeperEvaluationEntity getReferenceById(Long aLong) { throw new UnsupportedOperationException(); }
        @Override public <S extends GatekeeperEvaluationEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { throw new UnsupportedOperationException(); }
        @Override public <S extends GatekeeperEvaluationEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { throw new UnsupportedOperationException(); }
        @Override public <S extends GatekeeperEvaluationEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { throw new UnsupportedOperationException(); }
        @Override public <S extends GatekeeperEvaluationEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { throw new UnsupportedOperationException(); }
        @Override public <S extends GatekeeperEvaluationEntity> long count(org.springframework.data.domain.Example<S> example) { throw new UnsupportedOperationException(); }
        @Override public <S extends GatekeeperEvaluationEntity> boolean exists(org.springframework.data.domain.Example<S> example) { throw new UnsupportedOperationException(); }
        @Override public <S extends GatekeeperEvaluationEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { throw new UnsupportedOperationException(); }
        @Override public List<GatekeeperEvaluationEntity> findAll(org.springframework.data.domain.Sort sort) { return findAll(); }
        @Override public org.springframework.data.domain.Page<GatekeeperEvaluationEntity> findAll(org.springframework.data.domain.Pageable pageable) { throw new UnsupportedOperationException(); }
    }

    static class FakeComplianceGatekeeperEventPublisher implements ComplianceGatekeeperEventPublisher {
        final List<PlatformEvent> evaluatedEvents = new ArrayList<>();
        final List<PlatformEvent> permittedEvents = new ArrayList<>();
        final List<PlatformEvent> deniedEvents = new ArrayList<>();

        @Override public void publishGatekeeperEvaluated(PlatformEvent event) { evaluatedEvents.add(event); }
        @Override public void publishAccessPermitted(PlatformEvent event) { permittedEvents.add(event); }
        @Override public void publishAccessDenied(PlatformEvent event) { deniedEvents.add(event); }
    }
}
