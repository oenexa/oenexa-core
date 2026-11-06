package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.compliance.dto.TrustScoreRequest;
import org.oenexa.compliance.dto.TrustScoreResponse;
import org.oenexa.compliance.entity.AmlAlertEntity;
import org.oenexa.compliance.entity.BlockchainScreeningEntity;
import org.oenexa.compliance.entity.CorporateKybEntity;
import org.oenexa.compliance.entity.DeviceIntelligenceEntity;
import org.oenexa.compliance.entity.FraudAssessmentEntity;
import org.oenexa.compliance.entity.TrustProfileEntity;
import org.oenexa.compliance.kafka.TrustEngineEventPublisher;
import org.oenexa.compliance.repository.TrustProfileRepository;
import org.oenexa.compliance.service.impl.TrustEngineServiceImpl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class TrustEngineServiceTest {

    private FakeTrustProfileRepository fakeRepo;
    private FakeTrustEngineEventPublisher fakePublisher;
    private DeviceIntelligenceServiceTest.FakeDeviceIntelligenceRepository fakeDeviceRepo;
    private AmlMonitoringServiceTest.FakeAmlAlertRepository fakeAmlRepo;
    private FraudDetectionServiceTest.FakeFraudAssessmentRepository fakeFraudRepo;
    private BlockchainComplianceServiceTest.FakeBlockchainScreeningRepository fakeChainRepo;
    private CorporateKybServiceTest.FakeCorporateKybRepository fakeKybRepo;
    private TrustEngineService trustEngineService;

    @BeforeEach
    void setUp() {
        fakeRepo = new FakeTrustProfileRepository();
        fakePublisher = new FakeTrustEngineEventPublisher();
        fakeDeviceRepo = new DeviceIntelligenceServiceTest.FakeDeviceIntelligenceRepository();
        fakeAmlRepo = new AmlMonitoringServiceTest.FakeAmlAlertRepository();
        fakeFraudRepo = new FraudDetectionServiceTest.FakeFraudAssessmentRepository();
        fakeChainRepo = new BlockchainComplianceServiceTest.FakeBlockchainScreeningRepository();
        fakeKybRepo = new CorporateKybServiceTest.FakeCorporateKybRepository();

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
        // Device clean
        DeviceIntelligenceEntity dev = new DeviceIntelligenceEntity();
        dev.setCustomerId("cust-dyn-clean");
        dev.setProxyOrVpn(false);
        dev.setRootedOrJailbroken(false);
        dev.setEmulator(false);
        dev.setTor(false);
        fakeDeviceRepo.save(dev);

        // KYB verified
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
        // 1. Rooted only
        DeviceIntelligenceEntity dev1 = new DeviceIntelligenceEntity();
        dev1.setCustomerId("cust-dyn-dev1");
        dev1.setRootedOrJailbroken(true);
        dev1.setEmulator(false);
        dev1.setTor(false);
        fakeDeviceRepo.save(dev1);
        assertThat(trustEngineService.evaluateTrustDynamically("cust-dyn-dev1").deviceScore()).isEqualTo(200);

        // 2. Emulator only
        DeviceIntelligenceEntity dev2 = new DeviceIntelligenceEntity();
        dev2.setCustomerId("cust-dyn-dev2");
        dev2.setRootedOrJailbroken(false);
        dev2.setEmulator(true);
        dev2.setTor(false);
        fakeDeviceRepo.save(dev2);
        assertThat(trustEngineService.evaluateTrustDynamically("cust-dyn-dev2").deviceScore()).isEqualTo(200);

        // 3. Tor only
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
        // Critical alert
        AmlAlertEntity crit = new AmlAlertEntity();
        crit.setAlertId("A-CRIT-DYN");
        crit.setCustomerId("cust-dyn-aml1");
        crit.setStatus("OPEN");
        crit.setSeverity("CRITICAL");
        fakeAmlRepo.save(crit);

        TrustScoreResponse resp1 = trustEngineService.evaluateTrustDynamically("cust-dyn-aml1");
        assertThat(resp1.amlScore()).isEqualTo(900);

        // High alert
        AmlAlertEntity high = new AmlAlertEntity();
        high.setAlertId("A-HIGH-DYN");
        high.setCustomerId("cust-dyn-aml2");
        high.setStatus("OPEN");
        high.setSeverity("HIGH");
        fakeAmlRepo.save(high);

        TrustScoreResponse resp2 = trustEngineService.evaluateTrustDynamically("cust-dyn-aml2");
        assertThat(resp2.amlScore()).isEqualTo(600);

        // Low alert (non-empty alerts, not critical, not high -> 200)
        AmlAlertEntity low = new AmlAlertEntity();
        low.setAlertId("A-LOW-DYN");
        low.setCustomerId("cust-dyn-aml3");
        low.setStatus("OPEN");
        low.setSeverity("LOW");
        fakeAmlRepo.save(low);

        TrustScoreResponse resp3 = trustEngineService.evaluateTrustDynamically("cust-dyn-aml3");
        assertThat(resp3.amlScore()).isEqualTo(200);

        // Closed critical alert + open low alert (covers false branches on status and severity)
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
        // Non-empty fraud assessment
        FraudAssessmentEntity fraud = new FraudAssessmentEntity();
        fraud.setAssessmentId("FRAUD-DYN");
        fraud.setCustomerId("cust-dyn-fb");
        fraud.setFraudScore(350);
        fakeFraudRepo.save(fraud);

        // Non-blocked blockchain screening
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
        // Blocked chain
        BlockchainScreeningEntity chain = new BlockchainScreeningEntity();
        chain.setWalletAddress("0xblocked-dyn");
        chain.setBlocked(true);
        chain.setRiskScore(99);
        fakeChainRepo.save(chain);

        // Rejected KYB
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

    // Zero-Mock In-Memory Fake Repository
    static class FakeTrustProfileRepository implements TrustProfileRepository {
        private final Map<String, TrustProfileEntity> storage = new HashMap<>();

        @Override
        public Optional<TrustProfileEntity> findByCustomerId(String customerId) {
            return Optional.ofNullable(storage.get(customerId));
        }

        @Override
        public <S extends TrustProfileEntity> S save(S entity) {
            storage.put(entity.getCustomerId(), entity);
            return entity;
        }

        @Override public <S extends TrustProfileEntity> List<S> saveAll(Iterable<S> entities) { throw new UnsupportedOperationException(); }
        @Override public Optional<TrustProfileEntity> findById(Long aLong) { throw new UnsupportedOperationException(); }
        @Override public boolean existsById(Long aLong) { throw new UnsupportedOperationException(); }
        @Override public List<TrustProfileEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<TrustProfileEntity> findAllById(Iterable<Long> longs) { throw new UnsupportedOperationException(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long aLong) { throw new UnsupportedOperationException(); }
        @Override public void delete(TrustProfileEntity entity) { storage.remove(entity.getCustomerId()); }
        @Override public void deleteAllById(Iterable<? extends Long> longs) { throw new UnsupportedOperationException(); }
        @Override public void deleteAll(Iterable<? extends TrustProfileEntity> entities) { storage.clear(); }
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends TrustProfileEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends TrustProfileEntity> List<S> saveAllAndFlush(Iterable<S> entities) { throw new UnsupportedOperationException(); }
        @Override public void deleteAllInBatch(Iterable<TrustProfileEntity> entities) { storage.clear(); }
        @Override public void deleteAllByIdInBatch(Iterable<Long> longs) { throw new UnsupportedOperationException(); }
        @Override public void deleteAllInBatch() { storage.clear(); }
        @Override public TrustProfileEntity getOne(Long aLong) { throw new UnsupportedOperationException(); }
        @Override public TrustProfileEntity getById(Long aLong) { throw new UnsupportedOperationException(); }
        @Override public TrustProfileEntity getReferenceById(Long aLong) { throw new UnsupportedOperationException(); }
        @Override public <S extends TrustProfileEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { throw new UnsupportedOperationException(); }
        @Override public <S extends TrustProfileEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { throw new UnsupportedOperationException(); }
        @Override public <S extends TrustProfileEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { throw new UnsupportedOperationException(); }
        @Override public <S extends TrustProfileEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { throw new UnsupportedOperationException(); }
        @Override public <S extends TrustProfileEntity> long count(org.springframework.data.domain.Example<S> example) { throw new UnsupportedOperationException(); }
        @Override public <S extends TrustProfileEntity> boolean exists(org.springframework.data.domain.Example<S> example) { throw new UnsupportedOperationException(); }
        @Override public <S extends TrustProfileEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { throw new UnsupportedOperationException(); }
        @Override public List<TrustProfileEntity> findAll(org.springframework.data.domain.Sort sort) { return findAll(); }
        @Override public org.springframework.data.domain.Page<TrustProfileEntity> findAll(org.springframework.data.domain.Pageable pageable) { throw new UnsupportedOperationException(); }
    }

    static class FakeTrustEngineEventPublisher implements TrustEngineEventPublisher {
        final List<PlatformEvent> publishedEvents = new ArrayList<>();

        @Override
        public void publishTrustEvaluated(PlatformEvent event) {
            publishedEvents.add(event);
        }
    }
}
