package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.AmlPatternType;
import org.oenexa.common.constant.BlockchainRiskCategory;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.common.dto.ComplianceEvaluationResult;
import org.oenexa.common.exception.ComplianceViolationException;
import org.oenexa.compliance.dto.BlockchainScreeningRequest;
import org.oenexa.compliance.dto.BlockchainScreeningResponse;
import org.oenexa.compliance.dto.ComplianceAction;
import org.oenexa.compliance.dto.GoldenRuleEvaluationRequest;
import org.oenexa.compliance.dto.OnChainTransactionEvaluationRequest;
import org.oenexa.compliance.dto.OnChainTransactionEvaluationResponse;
import org.oenexa.compliance.dto.TrustScoreRequest;
import org.oenexa.compliance.dto.TrustScoreResponse;
import org.oenexa.compliance.entity.AmlAlertEntity;
import org.oenexa.compliance.entity.FraudAssessmentEntity;
import org.oenexa.compliance.service.impl.ComplianceGatekeeperServiceImpl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ComplianceGatekeeperServiceTest {

    private StubTrustEngineService stubTrust;
    private AmlMonitoringServiceTest.FakeAmlAlertRepository fakeAmlRepo;
    private FraudDetectionServiceTest.FakeFraudAssessmentRepository fakeFraudRepo;
    private StubBlockchainComplianceService stubChain;
    private ComplianceGatekeeperService gatekeeperService;

    @BeforeEach
    void setUp() {
        stubTrust = new StubTrustEngineService();
        fakeAmlRepo = new AmlMonitoringServiceTest.FakeAmlAlertRepository();
        fakeFraudRepo = new FraudDetectionServiceTest.FakeFraudAssessmentRepository();
        stubChain = new StubBlockchainComplianceService();
        gatekeeperService = new ComplianceGatekeeperServiceImpl(
                stubTrust, fakeAmlRepo, fakeFraudRepo, stubChain
        );
    }

    @Test
    @DisplayName("Given trusted customer with clean AML/Fraud/Blockchain, When evaluateAccess is called, Then access is APPROVED under Golden Rule")
    void testEvaluateAccess_Approved() {
        // Given
        stubTrust.response = new TrustScoreResponse(
                "cust-clean", 950, TrustTier.TRUSTED, 950, 900, 50, 50, 0, 900, 950, "sig-clean", LocalDateTime.now()
        );
        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "cust-clean", "TRADING", new BigDecimal("1000.00"), "USD",
                "0x742d35cc6634c0532925a3b844bc454e4438f44e", "ETHEREUM", "dev-1", "corr-1"
        );

        // When
        ComplianceEvaluationResult result = gatekeeperService.evaluateAccess(request);

        // Then
        assertThat(result.approved()).isTrue();
        assertThat(result.auditSignature()).isNotBlank();
        assertThat(result.violations()).isEmpty();
    }

    @Test
    @DisplayName("Given amount > 50,000, null correlationId, null walletAddress, and closed critical alert, When evaluateAccess is called, Then access is APPROVED with L3_ENHANCED")
    void testEvaluateAccess_HighAmountAndClosedAlert() {
        // Given
        stubTrust.response = new TrustScoreResponse(
                "cust-high", 920, TrustTier.TRUSTED, 920, 900, 50, 50, 0, 900, 920, "sig", LocalDateTime.now()
        );
        AmlAlertEntity closedAlert = new AmlAlertEntity();
        closedAlert.setAlertId("A-CLOSED");
        closedAlert.setCustomerId("cust-high");
        closedAlert.setStatus("CLOSED");
        closedAlert.setSeverity("CRITICAL");
        fakeAmlRepo.save(closedAlert);

        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "cust-high", "TRADING", new BigDecimal("75000.00"), "USD",
                null, null, "dev-1", null
        );

        // When
        ComplianceEvaluationResult result = gatekeeperService.evaluateAccess(request);

        // Then
        assertThat(result.approved()).isTrue();
        assertThat(result.correlationId()).isNotBlank();
    }

    @Test
    @DisplayName("Given null amount, blank wallet address, and open LOW severity AML alert, When evaluateAccess is called, Then access is APPROVED")
    void testEvaluateAccess_NullAmountAndLowAlert() {
        // Given
        stubTrust.response = new TrustScoreResponse(
                "cust-null-amt", 750, TrustTier.LOW_RISK, 750, 750, 50, 50, 0, 750, 750, "sig", LocalDateTime.now()
        );
        AmlAlertEntity lowAlert = new AmlAlertEntity();
        lowAlert.setAlertId("A-LOW");
        lowAlert.setCustomerId("cust-null-amt");
        lowAlert.setStatus("OPEN");
        lowAlert.setSeverity("LOW");
        fakeAmlRepo.save(lowAlert);

        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "cust-null-amt", "LOGIN", null, "USD",
                "   ", null, null, "corr-null"
        );

        // When
        ComplianceEvaluationResult result = gatekeeperService.evaluateAccess(request);

        // Then
        assertThat(result.approved()).isTrue();
    }

    @Test
    @DisplayName("Given restricted trust tier (< 300), When evaluateAccess is called, Then ComplianceViolationException is thrown")
    void testEvaluateAccess_RestrictedTrust() {
        // Given
        stubTrust.response = new TrustScoreResponse(
                "cust-bad-trust", 200, TrustTier.RESTRICTED, 100, 100, 900, 900, 900, 100, 100, "sig-bad", LocalDateTime.now()
        );
        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "cust-bad-trust", "WITHDRAWAL", new BigDecimal("500.00"), "USD",
                null, null, null, null
        );

        // When & Then
        assertThatThrownBy(() -> gatekeeperService.evaluateAccess(request))
                .isInstanceOf(ComplianceViolationException.class)
                .hasMessageContaining("TRUST_TIER_RESTRICTED");
    }

    @Test
    @DisplayName("Given open critical AML alert, When evaluateAccess is called, Then ComplianceViolationException is thrown")
    void testEvaluateAccess_OpenCriticalAml() {
        // Given
        stubTrust.response = new TrustScoreResponse(
                "cust-aml", 800, TrustTier.LOW_RISK, 800, 800, 100, 100, 50, 800, 800, "sig", LocalDateTime.now()
        );
        AmlAlertEntity alert = new AmlAlertEntity();
        alert.setAlertId("ALERT-CRIT");
        alert.setCustomerId("cust-aml");
        alert.setPatternType(AmlPatternType.SANCTION_MATCH);
        alert.setSeverity("CRITICAL");
        alert.setStatus("OPEN");
        fakeAmlRepo.save(alert);

        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "cust-aml", "DEPOSIT", new BigDecimal("2000.00"), "USD",
                null, null, null, null
        );

        // When & Then
        assertThatThrownBy(() -> gatekeeperService.evaluateAccess(request))
                .isInstanceOf(ComplianceViolationException.class)
                .hasMessageContaining("OPEN_CRITICAL_AML_ALERT");
    }

    @Test
    @DisplayName("Given critical fraud assessment, When evaluateAccess is called, Then ComplianceViolationException is thrown")
    void testEvaluateAccess_CriticalFraud() {
        // Given
        stubTrust.response = new TrustScoreResponse(
                "cust-fraud", 800, TrustTier.LOW_RISK, 800, 800, 100, 100, 50, 800, 800, "sig", LocalDateTime.now()
        );
        FraudAssessmentEntity fraud = new FraudAssessmentEntity();
        fraud.setAssessmentId("FRAUD-CRIT");
        fraud.setCustomerId("cust-fraud");
        fraud.setFraudScore(850);
        fakeFraudRepo.save(fraud);

        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "cust-fraud", "TRANSFER", new BigDecimal("100.00"), "USD",
                null, null, null, null
        );

        // When & Then
        assertThatThrownBy(() -> gatekeeperService.evaluateAccess(request))
                .isInstanceOf(ComplianceViolationException.class)
                .hasMessageContaining("CRITICAL_FRAUD_RISK");
    }

    @Test
    @DisplayName("Given blocked blockchain mixer address with null network, When evaluateAccess is called, Then ComplianceViolationException is thrown")
    void testEvaluateAccess_BlockedChainAddressNullNetwork() {
        // Given
        stubTrust.response = new TrustScoreResponse(
                "cust-chain", 850, TrustTier.LOW_RISK, 850, 850, 50, 50, 0, 850, 850, "sig", LocalDateTime.now()
        );
        stubChain.response = new BlockchainScreeningResponse(
                "CHAIN-BLOCK", "0x8576acc5c05d6ce88f4e49bf65bdf0c62f91353c", "ETHEREUM", 99,
                BlockchainRiskCategory.CRITICAL, true, false, true, false, true, "MIXER", LocalDateTime.now()
        );

        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "cust-chain", "WITHDRAWAL", new BigDecimal("100.00"), "ETH",
                "0x8576acc5c05d6ce88f4e49bf65bdf0c62f91353c", null, null, null
        );

        // When & Then
        assertThatThrownBy(() -> gatekeeperService.evaluateAccess(request))
                .isInstanceOf(ComplianceViolationException.class)
                .hasMessageContaining("SANCTIONED_OR_MIXER_BLOCKCHAIN_EXPOSURE");
    }

    // Zero-Mock Stubs
    static class StubTrustEngineService implements TrustEngineService {
        TrustScoreResponse response;

        @Override
        public TrustScoreResponse evaluateAndRecordTrust(TrustScoreRequest request) {
            return response;
        }

        @Override
        public TrustScoreResponse getTrustProfile(String customerId) {
            return response != null ? response : new TrustScoreResponse(
                    customerId, 500, TrustTier.MEDIUM_RISK, 500, 500, 100, 100, 50, 500, 500, "sig", LocalDateTime.now()
            );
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
                    BlockchainRiskCategory.LOW, ComplianceAction.ALLOW, List.of(), false, null, "SIG-STUB", LocalDateTime.now()
            );
        }

        @Override
        public BlockchainScreeningResponse getScreeningByWallet(String walletAddress) {
            return screenWallet(new BlockchainScreeningRequest(walletAddress, "ETH", false, false, false));
        }
    }
}
