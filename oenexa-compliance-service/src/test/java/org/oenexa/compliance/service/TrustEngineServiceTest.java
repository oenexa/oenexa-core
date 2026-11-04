package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.compliance.dto.TrustScoreRequest;
import org.oenexa.compliance.dto.TrustScoreResponse;
import org.oenexa.compliance.entity.TrustProfileEntity;
import org.oenexa.compliance.repository.TrustProfileRepository;
import org.oenexa.compliance.service.impl.TrustEngineServiceImpl;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class TrustEngineServiceTest {

    private FakeTrustProfileRepository fakeRepo;
    private TrustEngineService trustEngineService;

    @BeforeEach
    void setUp() {
        fakeRepo = new FakeTrustProfileRepository();
        trustEngineService = new TrustEngineServiceImpl(fakeRepo);
    }

    @Test
    @DisplayName("Given high trust metrics, When evaluateAndRecordTrust is called, Then TRUSTED tier is returned with signature")
    void testEvaluateAndRecordTrust_TrustedTier() {
        // Given
        TrustScoreRequest request = new TrustScoreRequest(
                "cust-100", 950, 900, 50, 50, 0, 900, 950
        );

        // When
        TrustScoreResponse response = trustEngineService.evaluateAndRecordTrust(request);

        // Then
        assertThat(response).isNotNull();
        assertThat(response.customerId()).isEqualTo("cust-100");
        assertThat(response.trustScore()).isGreaterThanOrEqualTo(900);
        assertThat(response.trustTier()).isEqualTo(TrustTier.TRUSTED);
        assertThat(response.auditSignature()).isNotBlank();
    }

    @Test
    @DisplayName("Given high fraud and risk metrics, When evaluateAndRecordTrust is called, Then RESTRICTED tier is returned")
    void testEvaluateAndRecordTrust_RestrictedTier() {
        // Given
        TrustScoreRequest request = new TrustScoreRequest(
                "cust-bad", 100, 100, 950, 950, 900, 100, 100
        );

        // When
        TrustScoreResponse response = trustEngineService.evaluateAndRecordTrust(request);

        // Then
        assertThat(response.trustScore()).isLessThan(300);
        assertThat(response.trustTier()).isEqualTo(TrustTier.RESTRICTED);
    }

    @Test
    @DisplayName("Given an existing customer profile, When getTrustProfile is called, Then saved profile is returned")
    void testGetTrustProfile_Existing() {
        // Given
        TrustProfileEntity entity = new TrustProfileEntity();
        entity.setCustomerId("cust-200");
        entity.setTrustScore(750);
        entity.setTrustTier(TrustTier.LOW_RISK);
        entity.setAuditSignature("sig-200");
        fakeRepo.save(entity);

        // When
        TrustScoreResponse response = trustEngineService.getTrustProfile("cust-200");

        // Then
        assertThat(response.customerId()).isEqualTo("cust-200");
        assertThat(response.trustScore()).isEqualTo(750);
        assertThat(response.trustTier()).isEqualTo(TrustTier.LOW_RISK);
    }

    @Test
    @DisplayName("Given a non-existing customer profile, When getTrustProfile is called, Then default MEDIUM_RISK profile is returned")
    void testGetTrustProfile_Default() {
        // When
        TrustScoreResponse response = trustEngineService.getTrustProfile("cust-new");

        // Then
        assertThat(response.customerId()).isEqualTo("cust-new");
        assertThat(response.trustScore()).isEqualTo(500);
        assertThat(response.trustTier()).isEqualTo(TrustTier.MEDIUM_RISK);
        assertThat(response.auditSignature()).isNotBlank();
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
            if (entity.getId() == null) {
                entity.setId((long) storage.size() + 1);
            }
            if (entity.getCreatedAt() == null) {
                entity.setCreatedAt(LocalDateTime.now());
            }
            entity.setUpdatedAt(LocalDateTime.now());
            storage.put(entity.getCustomerId(), entity);
            return entity;
        }

        @Override public Optional<TrustProfileEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public java.util.List<TrustProfileEntity> findAll() { return new java.util.ArrayList<>(storage.values()); }
        @Override public java.util.List<TrustProfileEntity> findAllById(Iterable<Long> ids) { return java.util.List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(TrustProfileEntity entity) { storage.remove(entity.getCustomerId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends TrustProfileEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends TrustProfileEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends TrustProfileEntity> java.util.List<S> saveAllAndFlush(Iterable<S> entities) { return java.util.List.of(); }
        @Override public void deleteAllInBatch(Iterable<TrustProfileEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public TrustProfileEntity getOne(Long id) { return null; }
        @Override public TrustProfileEntity getById(Long id) { return null; }
        @Override public TrustProfileEntity getReferenceById(Long id) { return null; }
        @Override public <S extends TrustProfileEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends TrustProfileEntity> java.util.List<S> findAll(org.springframework.data.domain.Example<S> example) { return java.util.List.of(); }
        @Override public <S extends TrustProfileEntity> java.util.List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return java.util.List.of(); }
        @Override public <S extends TrustProfileEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends TrustProfileEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends TrustProfileEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends TrustProfileEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends TrustProfileEntity> java.util.List<S> saveAll(Iterable<S> entities) { return java.util.List.of(); }
        @Override public java.util.List<TrustProfileEntity> findAll(org.springframework.data.domain.Sort sort) { return java.util.List.of(); }
        @Override public org.springframework.data.domain.Page<TrustProfileEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }
}
