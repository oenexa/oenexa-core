package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.AmlPatternType;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.compliance.dto.AmlAlertDto;
import org.oenexa.compliance.dto.AmlEvaluationRequest;
import org.oenexa.compliance.entity.AmlAlertEntity;
import org.oenexa.compliance.repository.AmlAlertRepository;
import org.oenexa.compliance.service.impl.AmlMonitoringServiceImpl;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AmlMonitoringServiceTest {

    private FakeAmlAlertRepository fakeRepo;
    private AmlMonitoringService amlService;

    @BeforeEach
    void setUp() {
        fakeRepo = new FakeAmlAlertRepository();
        amlService = new AmlMonitoringServiceImpl(fakeRepo);
    }

    @Test
    @DisplayName("Given a direct sanction hit, When evaluateTransaction is called, Then CRITICAL alert is created")
    void testEvaluateTransaction_SanctionTarget() {
        // Given
        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-1", "tx-1", new BigDecimal("100.00"), "USD", "USA", false, true
        );

        // When
        AmlAlertDto alert = amlService.evaluateTransaction(request);

        // Then
        assertThat(alert.severity()).isEqualTo("CRITICAL");
        assertThat(alert.patternType()).isEqualTo(AmlPatternType.SANCTION_MATCH);
        assertThat(alert.status()).isEqualTo("OPEN");
    }

    @Test
    @DisplayName("Given a sanctioned jurisdiction, When evaluateTransaction is called, Then CRITICAL alert is created")
    void testEvaluateTransaction_SanctionedJurisdiction() {
        // Given
        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-2", "tx-2", new BigDecimal("500.00"), "EUR", "PRK", false, false
        );

        // When
        AmlAlertDto alert = amlService.evaluateTransaction(request);

        // Then
        assertThat(alert.severity()).isEqualTo("CRITICAL");
        assertThat(alert.patternType()).isEqualTo(AmlPatternType.SANCTION_MATCH);
    }

    @Test
    @DisplayName("Given non-sanctioned jurisdiction, When evaluateTransaction is called, Then clean response returned")
    void testEvaluateTransaction_NonSanctionedJurisdiction() {
        // Given
        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-2b", "tx-2b", new BigDecimal("500.00"), "EUR", "DEU", false, false
        );

        // When
        AmlAlertDto alert = amlService.evaluateTransaction(request);

        // Then
        assertThat(alert.status()).isEqualTo("CLEAN");
    }

    @Test
    @DisplayName("Given null counterparty jurisdiction and null amount, When evaluateTransaction is called, Then clean response returned")
    void testEvaluateTransaction_NullJurisdictionAndAmount() {
        // Given
        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-2c", "tx-2c", null, "EUR", null, false, false
        );

        // When
        AmlAlertDto alert = amlService.evaluateTransaction(request);

        // Then
        assertThat(alert.status()).isEqualTo("CLEAN");
    }

    @Test
    @DisplayName("Given a PEP exposed counterparty, When evaluateTransaction is called, Then HIGH alert is created")
    void testEvaluateTransaction_PepHit() {
        // Given
        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-3", "tx-3", new BigDecimal("1500.00"), "GBP", "GBR", true, false
        );

        // When
        AmlAlertDto alert = amlService.evaluateTransaction(request);

        // Then
        assertThat(alert.severity()).isEqualTo("HIGH");
        assertThat(alert.patternType()).isEqualTo(AmlPatternType.PEP_MATCH);
    }

    @Test
    @DisplayName("Given a structuring amount immediately below $10,000, When evaluateTransaction is called, Then STRUCTURING alert is created")
    void testEvaluateTransaction_Structuring() {
        // Given: $9,500 just under reporting threshold
        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-4", "tx-4", new BigDecimal("9500.00"), "USD", "CAN", false, false
        );

        // When
        AmlAlertDto alert = amlService.evaluateTransaction(request);

        // Then
        assertThat(alert.severity()).isEqualTo("HIGH");
        assertThat(alert.patternType()).isEqualTo(AmlPatternType.STRUCTURING);
    }

    @Test
    @DisplayName("Given clean parameters, When evaluateTransaction is called, Then CLEAN status is returned without open alert")
    void testEvaluateTransaction_Clean() {
        // Given
        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-clean", "tx-clean", new BigDecimal("500.00"), "USD", "USA", false, false
        );

        // When
        AmlAlertDto result = amlService.evaluateTransaction(request);

        // Then
        assertThat(result.status()).isEqualTo("CLEAN");
    }

    @Test
    @DisplayName("Given amount above structuring threshold, When evaluateTransaction is called, Then amount is not marked as structuring")
    void testEvaluateTransaction_AmountAboveStructuringLimit() {
        // Given: $15,000 is greater than $10,000 threshold
        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-clean-large", "tx-large", new BigDecimal("15000.00"), "USD", "USA", false, false
        );

        // When
        AmlAlertDto result = amlService.evaluateTransaction(request);

        // Then
        assertThat(result.status()).isEqualTo("CLEAN");
    }

    @Test
    @DisplayName("Given an open alert, When fileSarReport is called, Then SAR is filed and reference recorded")
    void testFileSarReport_Success() {
        // Given
        AmlAlertEntity alert = new AmlAlertEntity();
        alert.setAlertId("AML-ALERT-1");
        alert.setCustomerId("cust-sar");
        alert.setPatternType(AmlPatternType.STRUCTURING);
        alert.setStatus("OPEN");
        alert.setNarrative("Potential structuring detected");
        fakeRepo.save(alert);

        // When
        AmlAlertDto filed = amlService.fileSarReport("AML-ALERT-1", "Suspicious split deposits confirmed by analyst");

        // Then
        assertThat(filed.sarFiled()).isTrue();
        assertThat(filed.status()).isEqualTo("REPORTED_SAR");
        assertThat(filed.sarReference()).startsWith("FINCEN-SAR-");
    }

    @Test
    @DisplayName("Given a non-existent alert, When fileSarReport is called, Then ResourceNotFoundException is thrown")
    void testFileSarReport_NotFound() {
        assertThatThrownBy(() -> amlService.fileSarReport("NON_EXISTENT", "notes"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Given customer with alerts, When getAlertsByCustomer is called, Then list is returned")
    void testGetAlertsByCustomer() {
        // Given
        AmlAlertEntity alert1 = new AmlAlertEntity();
        alert1.setAlertId("A-1");
        alert1.setCustomerId("cust-list");
        alert1.setPatternType(AmlPatternType.SMURFING);
        fakeRepo.save(alert1);

        // When
        List<AmlAlertDto> alerts = amlService.getAlertsByCustomer("cust-list");

        // Then
        assertThat(alerts).hasSize(1);
    }

    @Test
    @DisplayName("Given alert with null createdAt, When mapToDto is invoked, Then default date is returned")
    void testMapToDto_NullCreatedAt() {
        fakeRepo.autoSetDates = false;
        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-null-date", "tx-null", new BigDecimal("100.00"), "USD", "USA", false, true
        );
        AmlAlertDto dto = amlService.evaluateTransaction(request);
        assertThat(dto.createdAt()).isNotNull();
    }

    // Zero-Mock In-Memory Fake Repository
    public static class FakeAmlAlertRepository implements AmlAlertRepository {
        private final Map<String, AmlAlertEntity> storage = new HashMap<>();
        boolean autoSetDates = true;

        @Override
        public Optional<AmlAlertEntity> findByAlertId(String alertId) {
            return Optional.ofNullable(storage.get(alertId));
        }

        @Override
        public List<AmlAlertEntity> findByCustomerId(String customerId) {
            return storage.values().stream()
                    .filter(a -> customerId.equals(a.getCustomerId()))
                    .toList();
        }

        @Override
        public List<AmlAlertEntity> findByStatus(String status) {
            return storage.values().stream()
                    .filter(a -> status.equals(a.getStatus()))
                    .toList();
        }

        @Override
        public <S extends AmlAlertEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId((long) storage.size() + 1);
            }
            if (autoSetDates) {
                if (entity.getCreatedAt() == null) {
                    entity.setCreatedAt(LocalDateTime.now());
                }
            } else {
                entity.setCreatedAt(null);
            }
            storage.put(entity.getAlertId(), entity);
            return entity;
        }

        @Override public Optional<AmlAlertEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<AmlAlertEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<AmlAlertEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(AmlAlertEntity entity) { storage.remove(entity.getAlertId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends AmlAlertEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends AmlAlertEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends AmlAlertEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<AmlAlertEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public AmlAlertEntity getOne(Long id) { return null; }
        @Override public AmlAlertEntity getById(Long id) { return null; }
        @Override public AmlAlertEntity getReferenceById(Long id) { return null; }
        @Override public <S extends AmlAlertEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends AmlAlertEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends AmlAlertEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends AmlAlertEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends AmlAlertEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends AmlAlertEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends AmlAlertEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends AmlAlertEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<AmlAlertEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<AmlAlertEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }
}
