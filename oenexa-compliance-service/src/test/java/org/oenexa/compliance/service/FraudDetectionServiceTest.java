package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.FraudType;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.compliance.dto.AccountTakeoverEvaluationRequest;
import org.oenexa.compliance.dto.AccountTakeoverEvaluationResponse;
import org.oenexa.compliance.dto.FraudAction;
import org.oenexa.compliance.dto.FraudRiskTier;
import org.oenexa.compliance.dto.FraudScreeningRequest;
import org.oenexa.compliance.dto.FraudScreeningResponse;
import org.oenexa.compliance.dto.TransactionFraudEvaluationRequest;
import org.oenexa.compliance.dto.TransactionFraudEvaluationResponse;
import org.oenexa.compliance.entity.FraudAssessmentEntity;
import org.oenexa.compliance.kafka.FraudComplianceEventPublisher;
import org.oenexa.compliance.repository.FraudAssessmentRepository;
import org.oenexa.compliance.service.impl.FraudDetectionServiceImpl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FraudDetectionServiceTest {

    private FakeFraudAssessmentRepository fakeRepo;
    private FakeFraudComplianceEventPublisher fakePublisher;
    private FraudEvaluationEngine engine;
    private FraudDetectionService fraudService;

    @BeforeEach
    void setUp() {
        fakeRepo = new FakeFraudAssessmentRepository();
        fakePublisher = new FakeFraudComplianceEventPublisher();
        engine = new FraudEvaluationEngine();
        fraudService = new FraudDetectionServiceImpl(fakeRepo, engine, fakePublisher);
    }

    @Test
    @DisplayName("Given deepfake and synthetic identity signals, When screenForFraud called, Then score >= 700 and action FREEZE")
    void testScreenForFraud_HighRiskSignals() {
        FraudScreeningRequest request = new FraudScreeningRequest(
                "cust-f1", "fake@oenexa.com", "1.2.3.4", "fp-123", true, true, false, false
        );

        FraudScreeningResponse response = fraudService.screenForFraud(request);

        assertThat(response.fraudScore()).isGreaterThanOrEqualTo(700);
        assertThat(response.recommendedAction()).isEqualTo("FREEZE");
        assertThat(response.isDeepfake()).isTrue();
        assertThat(response.isSyntheticIdentity()).isTrue();
        assertThat(fakePublisher.evaluatedEvents).hasSize(1);
        assertThat(fakePublisher.highRiskEvents).hasSize(1);
        assertThat(fakePublisher.actionTriggeredEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given ATO signal only, When screenForFraud called, Then score 350 and action ALLOW")
    void testScreenForFraud_ModerateSignal() {
        FraudScreeningRequest request = new FraudScreeningRequest(
                "cust-f2", "user@oenexa.com", "5.6.7.8", "fp-456", false, false, false, true
        );

        FraudScreeningResponse response = fraudService.screenForFraud(request);

        assertThat(response.fraudScore()).isEqualTo(350);
        assertThat(response.recommendedAction()).isEqualTo("ALLOW");
        assertThat(response.fraudType()).isEqualTo(FraudType.ACCOUNT_TAKEOVER);
        assertThat(fakePublisher.evaluatedEvents).hasSize(1);
        assertThat(fakePublisher.highRiskEvents).isEmpty();
        assertThat(fakePublisher.actionTriggeredEvents).isEmpty();
    }

    @Test
    @DisplayName("Given bot automation and ATO signals, When screenForFraud called, Then score 600 and action STEP_UP_MFA")
    void testScreenForFraud_StepUpMfa() {
        // base 50 + bot 250 + ato 300 = 600
        FraudScreeningRequest request = new FraudScreeningRequest(
                "cust-f3", "bot@oenexa.com", "9.10.11.12", "fp-bot", false, false, true, true
        );

        FraudScreeningResponse response = fraudService.screenForFraud(request);

        assertThat(response.fraudScore()).isEqualTo(600);
        assertThat(response.recommendedAction()).isEqualTo("STEP_UP_MFA");
        assertThat(fakePublisher.evaluatedEvents).hasSize(1);
        assertThat(fakePublisher.actionTriggeredEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given customer with assessments, When getAssessmentsByCustomer called, Then list is returned")
    void testGetAssessmentsByCustomer() {
        fakeRepo.autoSetDates = false;
        FraudAssessmentEntity entity = new FraudAssessmentEntity();
        entity.setAssessmentId("FRAUD-100");
        entity.setCustomerId("cust-list");
        entity.setFraudScore(100);
        entity.setFlaggedSignals(null); // test null signals fallback
        entity.setCreatedAt(null); // test null createdAt fallback
        fakeRepo.save(entity);

        List<FraudScreeningResponse> list = fraudService.getAssessmentsByCustomer("cust-list");

        assertThat(list).hasSize(1);
        assertThat(list.get(0).flaggedSignals()).isEmpty();
        assertThat(list.get(0).createdAt()).isNotNull();

        // Also test with non-null createdAt and non-null signals
        FraudAssessmentEntity entity2 = new FraudAssessmentEntity();
        entity2.setAssessmentId("FRAUD-101");
        entity2.setCustomerId("cust-list");
        entity2.setFraudScore(200);
        entity2.setFlaggedSignals("SOME_SIGNAL");
        entity2.setCreatedAt(LocalDateTime.now().minusHours(1));
        fakeRepo.save(entity2);

        List<FraudScreeningResponse> list2 = fraudService.getAssessmentsByCustomer("cust-list");
        assertThat(list2).hasSize(2);
        fakeRepo.autoSetDates = true;
    }

    @Test
    @DisplayName("Given clean transaction, When evaluateTransactionFraud called, Then ALLOW action and saved to repo")
    void testEvaluateTransactionFraud_Clean() {
        TransactionFraudEvaluationRequest req = new TransactionFraudEvaluationRequest(
                "c-clean", "tx-clean", 50.0, "USD", "CARD_CHARGE", "1.1.1.1", "fp", "US", "US"
        );

        TransactionFraudEvaluationResponse resp = fraudService.evaluateTransactionFraud(req);

        assertThat(resp.fraudScore()).isEqualTo(50);
        assertThat(resp.action()).isEqualTo(FraudAction.ALLOW);
        assertThat(fakeRepo.findAll()).hasSize(1);
        assertThat(fakePublisher.evaluatedEvents).hasSize(1);
        assertThat(fakePublisher.actionTriggeredEvents).isEmpty();
    }

    @Test
    @DisplayName("Given high-risk carding and volume surge, When evaluateTransactionFraud called, Then signals breakdown saved and action event published")
    void testEvaluateTransactionFraud_HighRisk() {
        TransactionFraudEvaluationRequest req = new TransactionFraudEvaluationRequest(
                "c-card", "tx-card", 6000.0, "USD", "TRANSFER", "2.2.2.2", "fp", "GB", "US",
                5, 7200, 1800, 4000.0, 1000.0, true, true
        );

        TransactionFraudEvaluationResponse resp = fraudService.evaluateTransactionFraud(req);

        assertThat(resp.fraudScore()).isGreaterThanOrEqualTo(800);
        assertThat(resp.action()).isEqualTo(FraudAction.FREEZE_IMMEDIATE);
        assertThat(fakeRepo.findAll()).hasSize(1);
        assertThat(fakePublisher.highRiskEvents).hasSize(1);
        assertThat(fakePublisher.actionTriggeredEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given ATO evaluation request, When evaluateAccountTakeover called, Then evaluation saved and events published")
    void testEvaluateAccountTakeover() {
        AccountTakeoverEvaluationRequest req = new AccountTakeoverEvaluationRequest(
                "c-ato", "3.3.3.3", "fp-ato", true, true, 6, 4, 600, 1200, "WITHDRAWAL"
        );

        AccountTakeoverEvaluationResponse resp = fraudService.evaluateAccountTakeover(req);

        assertThat(resp.atoDetected()).isTrue();
        assertThat(resp.action()).isEqualTo(FraudAction.FREEZE_IMMEDIATE);
        assertThat(fakeRepo.findAll()).hasSize(1);
        assertThat(fakePublisher.highRiskEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given existing assessment in repo, When getAssessmentById called, Then mapped response is returned")
    void testGetAssessmentById_Existing() {
        FraudAssessmentEntity entity = new FraudAssessmentEntity();
        entity.setAssessmentId("FRAUD-GET-1");
        entity.setCustomerId("c-get");
        entity.setTransactionId("tx-get");
        entity.setFraudScore(750);
        entity.setRiskTier(FraudRiskTier.HIGH);
        entity.setAction(FraudAction.MANUAL_REVIEW);
        entity.setFraudType(FraudType.TRANSACTION_FRAUD);
        entity.setFlaggedSignals("SIGNAL_A,SIGNAL_B");
        entity.setSignalBreakdown("CARDING_VELOCITY:250;TRANSACTIONAL_ANOMALY:450;INVALID_KEY_NO_VAL;CORRUPT_INT:xyz");
        entity.setAuditSignature("SIG-GET");
        entity.setUpdatedAt(LocalDateTime.now().minusHours(1));
        fakeRepo.save(entity);

        TransactionFraudEvaluationResponse resp = fraudService.getAssessmentById("FRAUD-GET-1");

        assertThat(resp.assessmentId()).isEqualTo("FRAUD-GET-1");
        assertThat(resp.fraudScore()).isEqualTo(750);
        assertThat(resp.flaggedSignals()).containsExactly("SIGNAL_A", "SIGNAL_B");
        assertThat(resp.signalBreakdown()).containsEntry("CARDING_VELOCITY", 250);
        assertThat(resp.signalBreakdown()).containsEntry("TRANSACTIONAL_ANOMALY", 450);
        assertThat(resp.auditSignature()).isEqualTo("SIG-GET");
    }

    @Test
    @DisplayName("Given existing assessment with null or blank fields, When getAssessmentById called, Then safe fallbacks used")
    void testGetAssessmentById_NullFieldsFallback() {
        FraudAssessmentEntity entity = new FraudAssessmentEntity();
        entity.setAssessmentId("FRAUD-NULLS");
        entity.setCustomerId("c-nulls");
        entity.setTransactionId(null);
        entity.setFraudScore(100);
        entity.setRiskTier(null);
        entity.setAction(null);
        entity.setFraudType(null);
        entity.setFlaggedSignals(null); // test null signals
        entity.setSignalBreakdown(null); // test null breakdown
        entity.setAuditSignature(null);
        entity.setUpdatedAt(null);
        fakeRepo.save(entity);

        TransactionFraudEvaluationResponse resp = fraudService.getAssessmentById("FRAUD-NULLS");

        assertThat(resp.transactionId()).isEqualTo("N/A");
        assertThat(resp.riskTier()).isEqualTo(FraudRiskTier.LOW);
        assertThat(resp.action()).isEqualTo(FraudAction.ALLOW);
        assertThat(resp.primaryFraudType()).isEqualTo(FraudType.TRANSACTION_FRAUD);
        assertThat(resp.flaggedSignals()).isEmpty();
        assertThat(resp.signalBreakdown()).isEmpty();
        assertThat(resp.auditSignature()).isEqualTo("SIG-DEFAULT");
        assertThat(resp.evaluatedAt()).isNotNull();

        // Also test with blank (non-null whitespace) signals and breakdown
        FraudAssessmentEntity entityBlank = new FraudAssessmentEntity();
        entityBlank.setAssessmentId("FRAUD-BLANK");
        entityBlank.setCustomerId("c-blank");
        entityBlank.setFlaggedSignals("   ");
        entityBlank.setSignalBreakdown("   ");
        fakeRepo.save(entityBlank);

        TransactionFraudEvaluationResponse respBlank = fraudService.getAssessmentById("FRAUD-BLANK");
        assertThat(respBlank.flaggedSignals()).isEmpty();
        assertThat(respBlank.signalBreakdown()).isEmpty();
    }

    @Test
    @DisplayName("Given non-existent assessment ID, When getAssessmentById called, Then IllegalArgumentException thrown")
    void testGetAssessmentById_NotFound() {
        assertThatThrownBy(() -> fraudService.getAssessmentById("FRAUD-NONEXISTENT"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Fraud assessment not found: FRAUD-NONEXISTENT");
    }

    // --- Fake Repository and Publisher ---

    public static class FakeFraudComplianceEventPublisher implements FraudComplianceEventPublisher {
        public final List<PlatformEvent> evaluatedEvents = new ArrayList<>();
        public final List<PlatformEvent> highRiskEvents = new ArrayList<>();
        public final List<PlatformEvent> actionTriggeredEvents = new ArrayList<>();

        @Override
        public void publishFraudEvaluated(PlatformEvent event) { evaluatedEvents.add(event); }

        @Override
        public void publishHighRiskDetected(PlatformEvent event) { highRiskEvents.add(event); }

        @Override
        public void publishActionTriggered(PlatformEvent event) { actionTriggeredEvents.add(event); }
    }

    public static class FakeFraudAssessmentRepository implements FraudAssessmentRepository {
        private final Map<String, FraudAssessmentEntity> storage = new ConcurrentHashMap<>();
        private final AtomicLong seq = new AtomicLong(1);
        public boolean autoSetDates = true;

        @Override
        public Optional<FraudAssessmentEntity> findByAssessmentId(String assessmentId) {
            return Optional.ofNullable(storage.get(assessmentId));
        }

        @Override
        public List<FraudAssessmentEntity> findByCustomerId(String customerId) {
            return storage.values().stream()
                    .filter(f -> customerId.equals(f.getCustomerId()))
                    .toList();
        }

        @Override
        public Optional<FraudAssessmentEntity> findByTransactionId(String transactionId) {
            return storage.values().stream()
                    .filter(f -> transactionId.equals(f.getTransactionId()))
                    .findFirst();
        }

        @Override
        public <S extends FraudAssessmentEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId(seq.getAndIncrement());
            }
            if (autoSetDates && entity.getCreatedAt() == null) {
                entity.setCreatedAt(LocalDateTime.now());
            }
            storage.put(entity.getAssessmentId(), entity);
            return entity;
        }

        @Override public Optional<FraudAssessmentEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<FraudAssessmentEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<FraudAssessmentEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(FraudAssessmentEntity entity) { storage.remove(entity.getAssessmentId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends FraudAssessmentEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends FraudAssessmentEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends FraudAssessmentEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<FraudAssessmentEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public FraudAssessmentEntity getOne(Long id) { return null; }
        @Override public FraudAssessmentEntity getById(Long id) { return null; }
        @Override public FraudAssessmentEntity getReferenceById(Long id) { return null; }
        @Override public <S extends FraudAssessmentEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends FraudAssessmentEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends FraudAssessmentEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends FraudAssessmentEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends FraudAssessmentEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends FraudAssessmentEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends FraudAssessmentEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends FraudAssessmentEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<FraudAssessmentEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<FraudAssessmentEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }
}
