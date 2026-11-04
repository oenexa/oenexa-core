package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.FraudType;
import org.oenexa.compliance.dto.FraudScreeningRequest;
import org.oenexa.compliance.dto.FraudScreeningResponse;
import org.oenexa.compliance.entity.FraudAssessmentEntity;
import org.oenexa.compliance.repository.FraudAssessmentRepository;
import org.oenexa.compliance.service.impl.FraudDetectionServiceImpl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class FraudDetectionServiceTest {

    private FakeFraudAssessmentRepository fakeRepo;
    private FraudDetectionService fraudService;

    @BeforeEach
    void setUp() {
        fakeRepo = new FakeFraudAssessmentRepository();
        fraudService = new FraudDetectionServiceImpl(fakeRepo);
    }

    @Test
    @DisplayName("Given deepfake and synthetic identity signals, When screenForFraud is called, Then score >= 700 and action FREEZE")
    void testScreenForFraud_HighRiskSignals() {
        // Given
        FraudScreeningRequest request = new FraudScreeningRequest(
                "cust-f1", "fake@oenexa.com", "1.2.3.4", "fp-123", true, true, false, false
        );

        // When
        FraudScreeningResponse response = fraudService.screenForFraud(request);

        // Then
        assertThat(response.fraudScore()).isGreaterThanOrEqualTo(700);
        assertThat(response.recommendedAction()).isEqualTo("FREEZE");
        assertThat(response.isDeepfake()).isTrue();
        assertThat(response.isSyntheticIdentity()).isTrue();
    }

    @Test
    @DisplayName("Given ATO signal only, When screenForFraud is called, Then score 350 and action ALLOW")
    void testScreenForFraud_ModerateSignal() {
        // Given
        FraudScreeningRequest request = new FraudScreeningRequest(
                "cust-f2", "user@oenexa.com", "5.6.7.8", "fp-456", false, false, false, true
        );

        // When
        FraudScreeningResponse response = fraudService.screenForFraud(request);

        // Then
        assertThat(response.fraudScore()).isEqualTo(350);
        assertThat(response.recommendedAction()).isEqualTo("ALLOW");
        assertThat(response.fraudType()).isEqualTo(FraudType.ACCOUNT_TAKEOVER);
    }

    @Test
    @DisplayName("Given bot automation and ATO signals, When screenForFraud is called, Then score >= 400 and action STEP_UP_MFA")
    void testScreenForFraud_StepUpMfa() {
        // Given: base 50 + bot 250 + ato 300 = 600
        FraudScreeningRequest request = new FraudScreeningRequest(
                "cust-f3", "bot@oenexa.com", "9.10.11.12", "fp-bot", false, false, true, true
        );

        // When
        FraudScreeningResponse response = fraudService.screenForFraud(request);

        // Then
        assertThat(response.fraudScore()).isEqualTo(600);
        assertThat(response.recommendedAction()).isEqualTo("STEP_UP_MFA");
    }

    @Test
    @DisplayName("Given customer with assessments, When getAssessmentsByCustomer is called, Then list is returned")
    void testGetAssessmentsByCustomer() {
        // Given
        FraudAssessmentEntity entity = new FraudAssessmentEntity();
        entity.setAssessmentId("FRAUD-100");
        entity.setCustomerId("cust-list");
        entity.setFraudScore(100);
        fakeRepo.save(entity);

        // When
        List<FraudScreeningResponse> list = fraudService.getAssessmentsByCustomer("cust-list");

        // Then
        assertThat(list).hasSize(1);
    }

    @Test
    @DisplayName("Given assessment with null createdAt, When mapped to response, Then default timestamp is assigned")
    void testScreenForFraud_NullCreatedAt() {
        fakeRepo.autoSetDates = false;
        FraudScreeningRequest request = new FraudScreeningRequest(
                "cust-date-null", "user@oenexa.com", "1.2.3.4", "fp-1", false, false, false, false
        );
        FraudScreeningResponse response = fraudService.screenForFraud(request);
        assertThat(response.createdAt()).isNotNull();
    }

    // Zero-Mock In-Memory Fake Repository
    public static class FakeFraudAssessmentRepository implements FraudAssessmentRepository {
        private final Map<String, FraudAssessmentEntity> storage = new HashMap<>();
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
        public <S extends FraudAssessmentEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId((long) storage.size() + 1);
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
