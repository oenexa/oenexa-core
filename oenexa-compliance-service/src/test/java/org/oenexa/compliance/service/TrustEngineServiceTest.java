package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.compliance.dto.TrustScoreRequest;
import org.oenexa.compliance.dto.TrustScoreResponse;
import org.oenexa.compliance.service.fake.ComplianceTestSecretHelper;
import org.oenexa.compliance.service.fake.FakeAmlRepositories.FakeAmlAlertRepository;
import org.oenexa.compliance.service.fake.FakeBlockchainAndFraudRepositories.FakeBlockchainScreeningRepository;
import org.oenexa.compliance.service.fake.FakeBlockchainAndFraudRepositories.FakeFraudAssessmentRepository;
import org.oenexa.compliance.service.fake.FakeDeviceRepositories.FakeDeviceIntelligenceRepository;
import org.oenexa.compliance.service.fake.FakeKybRepositories.FakeCorporateKybRepository;
import org.oenexa.compliance.service.fake.FakeTrustRepositories.FakeTrustEngineEventPublisher;
import org.oenexa.compliance.service.fake.FakeTrustRepositories.FakeTrustProfileRepository;
import org.oenexa.compliance.service.impl.TrustEngineServiceImpl;

import static org.assertj.core.api.Assertions.assertThat;

class TrustEngineServiceTest {

    private FakeTrustProfileRepository fakeRepo;
    private FakeTrustEngineEventPublisher fakePublisher;
    private FakeDeviceIntelligenceRepository fakeDeviceRepo;
    private FakeAmlAlertRepository fakeAmlRepo;
    private FakeFraudAssessmentRepository fakeFraudRepo;
    private FakeBlockchainScreeningRepository fakeChainRepo;
    private FakeCorporateKybRepository fakeKybRepo;
    private TrustEngineService trustEngineService;

    @BeforeEach
    void setUp() {
        ComplianceTestSecretHelper.ensureTestSecret();
        fakeRepo = new FakeTrustProfileRepository();
        fakePublisher = new FakeTrustEngineEventPublisher();
        fakeDeviceRepo = new FakeDeviceIntelligenceRepository();
        fakeAmlRepo = new FakeAmlAlertRepository();
        fakeFraudRepo = new FakeFraudAssessmentRepository();
        fakeChainRepo = new FakeBlockchainScreeningRepository();
        fakeKybRepo = new FakeCorporateKybRepository();

        trustEngineService = new TrustEngineServiceImpl(
                fakeRepo,
                fakePublisher,
                fakeDeviceRepo,
                fakeAmlRepo,
                fakeFraudRepo,
                fakeChainRepo,
                fakeKybRepo
        );
    }

    @Test
    @DisplayName("Given high trust metrics across 7 vectors, When evaluateAndRecordTrust called, Then TRUSTED tier returned")
    void testEvaluateAndRecordTrust_TrustedTier() {
        TrustScoreRequest request = new TrustScoreRequest(
                "cust-100", 950, 900, 50, 50, 0, 900, 950, 0, 950, 400
        );

        TrustScoreResponse response = trustEngineService.evaluateAndRecordTrust(request);

        assertThat(response).isNotNull();
        assertThat(response.customerId()).isEqualTo("cust-100");
        assertThat(response.trustScore()).isGreaterThanOrEqualTo(900);
        assertThat(response.trustTier()).isEqualTo(TrustTier.TRUSTED);
        assertThat(response.auditSignature()).isNotBlank();
        assertThat(fakePublisher.publishedEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given low-risk metrics, When evaluateAndRecordTrust called, Then LOW_RISK tier returned")
    void testEvaluateAndRecordTrust_LowRiskTier() {
        TrustScoreRequest request = new TrustScoreRequest(
                "cust-low", 750, 750, 100, 100, 50, 750, 750, 50, 800, 200
        );

        TrustScoreResponse response = trustEngineService.evaluateAndRecordTrust(request);

        assertThat(response.trustScore()).isBetween(700, 899);
        assertThat(response.trustTier()).isEqualTo(TrustTier.LOW_RISK);
    }

    @Test
    @DisplayName("Given medium-risk metrics, When evaluateAndRecordTrust called, Then MEDIUM_RISK tier returned")
    void testEvaluateAndRecordTrust_MediumRiskTier() {
        TrustScoreRequest request = new TrustScoreRequest(
                "cust-med", 550, 550, 300, 300, 250, 500, 500, 200, 600, 100
        );

        TrustScoreResponse response = trustEngineService.evaluateAndRecordTrust(request);

        assertThat(response.trustScore()).isBetween(500, 699);
        assertThat(response.trustTier()).isEqualTo(TrustTier.MEDIUM_RISK);
    }

    @Test
    @DisplayName("Given high-risk metrics, When evaluateAndRecordTrust called, Then HIGH_RISK tier returned")
    void testEvaluateAndRecordTrust_HighRiskTier() {
        TrustScoreRequest request = new TrustScoreRequest(
                "cust-high", 400, 350, 550, 500, 500, 300, 300, 450, 400, 45
        );

        TrustScoreResponse response = trustEngineService.evaluateAndRecordTrust(request);

        assertThat(response.trustScore()).isBetween(300, 499);
        assertThat(response.trustTier()).isEqualTo(TrustTier.HIGH_RISK);
    }

    @Test
    @DisplayName("Given critical fraud and risk metrics, When evaluateAndRecordTrust called, Then RESTRICTED tier returned")
    void testEvaluateAndRecordTrust_RestrictedTier() {
        TrustScoreRequest request = new TrustScoreRequest(
                "cust-bad", 100, 100, 950, 950, 900, 100, 100, 950, 100, 10
        );

        TrustScoreResponse response = trustEngineService.evaluateAndRecordTrust(request);

        assertThat(response.trustScore()).isLessThan(300);
        assertThat(response.trustTier()).isEqualTo(TrustTier.RESTRICTED);
    }

    @Test
    @DisplayName("Given various vintage day thresholds, When evaluateAndRecordTrust called, Then all vintage branches executed")
    void testEvaluateAndRecordTrust_VintageBranches() {
        // >= 365 days
        TrustScoreRequest req1 = new TrustScoreRequest("c-v1", 800, 800, 50, 50, 50, 800, 800, 50, 800, 365);
        assertThat(trustEngineService.evaluateAndRecordTrust(req1).trustScore()).isGreaterThan(700);

        // >= 180 days
        TrustScoreRequest req2 = new TrustScoreRequest("c-v2", 800, 800, 50, 50, 50, 800, 800, 50, 800, 185);
        assertThat(trustEngineService.evaluateAndRecordTrust(req2).trustScore()).isGreaterThan(700);

        // >= 90 days
        TrustScoreRequest req3 = new TrustScoreRequest("c-v3", 800, 800, 50, 50, 50, 800, 800, 50, 800, 95);
        assertThat(trustEngineService.evaluateAndRecordTrust(req3).trustScore()).isGreaterThan(700);

        // >= 30 days
        TrustScoreRequest req4 = new TrustScoreRequest("c-v4", 800, 800, 50, 50, 50, 800, 800, 50, 800, 35);
        assertThat(trustEngineService.evaluateAndRecordTrust(req4).trustScore()).isGreaterThan(700);

        // > 0 days (e.g. 15 days)
        TrustScoreRequest req5 = new TrustScoreRequest("c-v5", 800, 800, 50, 50, 50, 800, 800, 50, 800, 15);
        assertThat(trustEngineService.evaluateAndRecordTrust(req5).trustScore()).isGreaterThan(700);

        // 0 days (legacy constructor without vintage days -> uses behavioralScore)
        TrustScoreRequest req6 = new TrustScoreRequest("c-v6", 800, 800, 50, 50, 50, 850, 800);
        assertThat(trustEngineService.evaluateAndRecordTrust(req6).trustScore()).isGreaterThan(700);
    }

    @Test
    @DisplayName("Given boundary conditions, When evaluateAndRecordTrust called, Then scores clamped to 0 and 1000")
    void testEvaluateAndRecordTrust_Clamping() {
        // Max score 1000 clamping
        TrustScoreRequest maxReq = new TrustScoreRequest("c-max", 1000, 1000, 0, 0, 0, 1000, 1000, 0, 1000, 500);
        TrustScoreResponse maxResp = trustEngineService.evaluateAndRecordTrust(maxReq);
        assertThat(maxResp.trustScore()).isEqualTo(1000);

        // Min score 0 clamping
        TrustScoreRequest minReq = new TrustScoreRequest("c-min", 0, 0, 1000, 1000, 1000, 0, 0, 1000, 0, 0);
        TrustScoreResponse minResp = trustEngineService.evaluateAndRecordTrust(minReq);
        assertThat(minResp.trustScore()).isEqualTo(0);
    }
}
