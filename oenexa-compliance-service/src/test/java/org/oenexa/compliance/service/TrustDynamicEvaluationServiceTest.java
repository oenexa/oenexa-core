package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.compliance.dto.TrustScoreResponse;
import org.oenexa.compliance.entity.AmlAlertEntity;
import org.oenexa.compliance.entity.BlockchainScreeningEntity;
import org.oenexa.compliance.entity.CorporateKybEntity;
import org.oenexa.compliance.entity.DeviceIntelligenceEntity;
import org.oenexa.compliance.entity.FraudAssessmentEntity;
import org.oenexa.compliance.entity.TrustProfileEntity;
import org.oenexa.compliance.service.fake.ComplianceTestSecretHelper;
import org.oenexa.compliance.service.fake.FakeAmlRepositories.FakeAmlAlertRepository;
import org.oenexa.compliance.service.fake.FakeBlockchainAndFraudRepositories.FakeBlockchainScreeningRepository;
import org.oenexa.compliance.service.fake.FakeBlockchainAndFraudRepositories.FakeFraudAssessmentRepository;
import org.oenexa.compliance.service.fake.FakeDeviceRepositories.FakeDeviceIntelligenceRepository;
import org.oenexa.compliance.service.fake.FakeKybRepositories.FakeCorporateKybRepository;
import org.oenexa.compliance.service.fake.FakeTrustRepositories.FakeTrustEngineEventPublisher;
import org.oenexa.compliance.service.fake.FakeTrustRepositories.FakeTrustProfileRepository;
import org.oenexa.compliance.service.impl.TrustEngineServiceImpl;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class TrustDynamicEvaluationServiceTest {

    private FakeTrustProfileRepository fakeRepo;
    private FakeTrustEngineEventPublisher fakePublisher;
    private FakeDeviceIntelligenceRepository fakeDeviceRepo;
    private FakeAmlAlertRepository fakeAmlRepo;
    private FakeFraudAssessmentRepository fakeFraudRepo;
    private FakeBlockchainScreeningRepository fakeChainRepo;
    private FakeCorporateKybRepository fakeKybRepo;
    private TrustEngineServiceImpl trustEngineService;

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
                fakeRepo, fakePublisher, fakeDeviceRepo, fakeAmlRepo, fakeFraudRepo, fakeChainRepo, fakeKybRepo
        );
    }

    @Test
    @DisplayName("Given existing customer profile, When getTrustProfile called, Then saved profile returned")
    void testGetTrustProfile_Existing() {
        TrustProfileEntity entity = new TrustProfileEntity();
        entity.setCustomerId("cust-200");
        entity.setTrustScore(750);
        entity.setTrustTier(TrustTier.LOW_RISK);
        entity.setAuditSignature("sig-200");
        entity.setUpdatedAt(LocalDateTime.now());
        fakeRepo.save(entity);

        TrustScoreResponse response = trustEngineService.getTrustProfile("cust-200");

        assertThat(response.customerId()).isEqualTo("cust-200");
        assertThat(response.trustScore()).isEqualTo(750);
        assertThat(response.trustTier()).isEqualTo(TrustTier.LOW_RISK);
    }

    @Test
    @DisplayName("Given non-existing customer profile, When getTrustProfile called, Then default MEDIUM_RISK profile returned")
    void testGetTrustProfile_Default() {
        TrustScoreResponse response = trustEngineService.getTrustProfile("cust-new");

        assertThat(response.customerId()).isEqualTo("cust-new");
        assertThat(response.trustScore()).isEqualTo(500);
        assertThat(response.trustTier()).isEqualTo(TrustTier.MEDIUM_RISK);
        assertThat(response.auditSignature()).isNotBlank();
    }

    @Test
    @DisplayName("Given clean telemetry across microservices, When evaluateTrustDynamically called, Then high trust score calculated")
    void testEvaluateTrustDynamically_CleanCustomer() {
        DeviceIntelligenceEntity dev = new DeviceIntelligenceEntity();
        dev.setCustomerId("cust-dyn-clean");
        dev.setProxyOrVpn(false);
        dev.setRootedOrJailbroken(false);
        dev.setEmulator(false);
        dev.setTor(false);
        fakeDeviceRepo.save(dev);

        CorporateKybEntity kyb = new CorporateKybEntity();
        kyb.setBusinessId("cust-dyn-clean");
        kyb.setDecision(ComplianceDecision.APPROVED);
        fakeKybRepo.save(kyb);

        TrustScoreResponse response = trustEngineService.evaluateTrustDynamically("cust-dyn-clean");

        assertThat(response).isNotNull();
        assertThat(response.trustScore()).isGreaterThan(700);
        assertThat(response.trustTier()).isIn(TrustTier.TRUSTED, TrustTier.LOW_RISK);
    }

    @Test
    @DisplayName("Given compromised device (jailbreak/root/emulator/tor), When evaluateTrustDynamically called, Then each branch is covered")
    void testEvaluateTrustDynamically_CompromisedDeviceBranches() {
        DeviceIntelligenceEntity dev1 = new DeviceIntelligenceEntity();
        dev1.setCustomerId("cust-dyn-dev1");
        dev1.setRootedOrJailbroken(true);
        dev1.setEmulator(false);
        dev1.setTor(false);
        fakeDeviceRepo.save(dev1);
        assertThat(trustEngineService.evaluateTrustDynamically("cust-dyn-dev1").deviceScore()).isEqualTo(200);

        DeviceIntelligenceEntity dev2 = new DeviceIntelligenceEntity();
        dev2.setCustomerId("cust-dyn-dev2");
        dev2.setRootedOrJailbroken(false);
        dev2.setEmulator(true);
        dev2.setTor(false);
        fakeDeviceRepo.save(dev2);
        assertThat(trustEngineService.evaluateTrustDynamically("cust-dyn-dev2").deviceScore()).isEqualTo(200);

        DeviceIntelligenceEntity dev3 = new DeviceIntelligenceEntity();
        dev3.setCustomerId("cust-dyn-dev3");
        dev3.setRootedOrJailbroken(false);
        dev3.setEmulator(false);
        dev3.setTor(true);
        fakeDeviceRepo.save(dev3);
        assertThat(trustEngineService.evaluateTrustDynamically("cust-dyn-dev3").deviceScore()).isEqualTo(200);
    }

    @Test
    @DisplayName("Given proxy/vpn device, When evaluateTrustDynamically called, Then intermediate device score assigned")
    void testEvaluateTrustDynamically_ProxyVpnDevice() {
        DeviceIntelligenceEntity dev = new DeviceIntelligenceEntity();
        dev.setCustomerId("cust-dyn-proxy");
        dev.setProxyOrVpn(true);
        dev.setRootedOrJailbroken(false);
        dev.setEmulator(false);
        dev.setTor(false);
        fakeDeviceRepo.save(dev);

        TrustScoreResponse response = trustEngineService.evaluateTrustDynamically("cust-dyn-proxy");
        assertThat(response.deviceScore()).isEqualTo(500);
    }

    @Test
    @DisplayName("Given critical or high or low AML alerts, When evaluateTrustDynamically called, Then correct AML risk penalty applied")
    void testEvaluateTrustDynamically_AmlAlerts() {
        AmlAlertEntity crit = new AmlAlertEntity();
        crit.setAlertId("A-CRIT-DYN");
        crit.setCustomerId("cust-dyn-aml1");
        crit.setStatus("OPEN");
        crit.setSeverity("CRITICAL");
        fakeAmlRepo.save(crit);

        TrustScoreResponse resp1 = trustEngineService.evaluateTrustDynamically("cust-dyn-aml1");
        assertThat(resp1.amlScore()).isEqualTo(900);

        AmlAlertEntity high = new AmlAlertEntity();
        high.setAlertId("A-HIGH-DYN");
        high.setCustomerId("cust-dyn-aml2");
        high.setStatus("OPEN");
        high.setSeverity("HIGH");
        fakeAmlRepo.save(high);

        TrustScoreResponse resp2 = trustEngineService.evaluateTrustDynamically("cust-dyn-aml2");
        assertThat(resp2.amlScore()).isEqualTo(600);

        AmlAlertEntity low = new AmlAlertEntity();
        low.setAlertId("A-LOW-DYN");
        low.setCustomerId("cust-dyn-aml3");
        low.setStatus("OPEN");
        low.setSeverity("LOW");
        fakeAmlRepo.save(low);

        TrustScoreResponse resp3 = trustEngineService.evaluateTrustDynamically("cust-dyn-aml3");
        assertThat(resp3.amlScore()).isEqualTo(200);

        AmlAlertEntity closedCrit = new AmlAlertEntity();
        closedCrit.setAlertId("A-CLOSED-DYN");
        closedCrit.setCustomerId("cust-dyn-aml-closed");
        closedCrit.setStatus("CLOSED");
        closedCrit.setSeverity("CRITICAL");
        fakeAmlRepo.save(closedCrit);

        AmlAlertEntity openLow = new AmlAlertEntity();
        openLow.setAlertId("A-LOW-OPEN-DYN");
        openLow.setCustomerId("cust-dyn-aml-closed");
        openLow.setStatus("OPEN");
        openLow.setSeverity("LOW");
        fakeAmlRepo.save(openLow);

        TrustScoreResponse respClosed = trustEngineService.evaluateTrustDynamically("cust-dyn-aml-closed");
        assertThat(respClosed.amlScore()).isEqualTo(200);
    }

    @Test
    @DisplayName("Given fraud and blockchain telemetry, When evaluateTrustDynamically called, Then accurate scores extracted")
    void testEvaluateTrustDynamically_FraudAndBlockchainScores() {
        FraudAssessmentEntity fraud = new FraudAssessmentEntity();
        fraud.setAssessmentId("FRAUD-DYN");
        fraud.setCustomerId("cust-dyn-fb");
        fraud.setFraudScore(350);
        fakeFraudRepo.save(fraud);

        BlockchainScreeningEntity chain = new BlockchainScreeningEntity();
        chain.setWalletAddress("cust-dyn-fb");
        chain.setBlocked(false);
        chain.setRiskScore(120);
        fakeChainRepo.save(chain);

        TrustScoreResponse resp = trustEngineService.evaluateTrustDynamically("cust-dyn-fb");
        assertThat(resp.fraudScore()).isEqualTo(350);
        assertThat(resp.blockchainRiskScore()).isEqualTo(120);
    }

    @Test
    @DisplayName("Given blocked blockchain screening or rejected KYB, When evaluateTrustDynamically called, Then penalties applied")
    void testEvaluateTrustDynamically_BlockedChainAndRejectedKyb() {
        BlockchainScreeningEntity chain = new BlockchainScreeningEntity();
        chain.setWalletAddress("0xblocked-dyn");
        chain.setBlocked(true);
        chain.setRiskScore(99);
        fakeChainRepo.save(chain);

        CorporateKybEntity kyb = new CorporateKybEntity();
        kyb.setBusinessId("0xblocked-dyn");
        kyb.setDecision(ComplianceDecision.REJECTED);
        fakeKybRepo.save(kyb);

        TrustScoreResponse resp = trustEngineService.evaluateTrustDynamically("0xblocked-dyn");
        assertThat(resp.blockchainRiskScore()).isEqualTo(900);
        assertThat(resp.kybScore()).isEqualTo(300);
    }

    @Test
    @DisplayName("Given no telemetry in repositories, When evaluateTrustDynamically called, Then safe baseline defaults assigned")
    void testEvaluateTrustDynamically_EmptyTelemetry() {
        TrustScoreResponse resp = trustEngineService.evaluateTrustDynamically("cust-empty");
        assertThat(resp.deviceScore()).isEqualTo(800);
        assertThat(resp.amlScore()).isEqualTo(50);
        assertThat(resp.fraudScore()).isEqualTo(50);
        assertThat(resp.blockchainRiskScore()).isEqualTo(0);
        assertThat(resp.kybScore()).isEqualTo(850);
    }
}
