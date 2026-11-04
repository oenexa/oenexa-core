package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.compliance.dto.CorporateKybDto;
import org.oenexa.compliance.dto.CorporateKybRequest;
import org.oenexa.compliance.entity.CorporateKybEntity;
import org.oenexa.compliance.repository.CorporateKybRepository;
import org.oenexa.compliance.service.impl.CorporateKybServiceImpl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CorporateKybServiceTest {

    private FakeCorporateKybRepository fakeRepo;
    private CorporateKybService kybService;

    @BeforeEach
    void setUp() {
        fakeRepo = new FakeCorporateKybRepository();
        kybService = new CorporateKybServiceImpl(fakeRepo);
    }

    @Test
    @DisplayName("Given verified registration, UBOs, and directors, When verifyBusiness is called, Then APPROVED decision is returned")
    void testVerifyBusiness_Approved() {
        // Given
        CorporateKybRequest request = new CorporateKybRequest(
                "biz-1", "REG-123456", "Oenexa Global Holdings Inc.", "USA",
                "[{\"name\":\"John Doe\",\"share\":51.0}]", true
        );

        // When
        CorporateKybDto dto = kybService.verifyBusiness(request);

        // Then
        assertThat(dto.decision()).isEqualTo(ComplianceDecision.APPROVED);
        assertThat(dto.corporateRiskRating()).isEqualTo("LOW");
        assertThat(dto.registrationVerified()).isTrue();
        assertThat(dto.uboIdentified()).isTrue();
        assertThat(dto.directorsVerified()).isTrue();
    }

    @Test
    @DisplayName("Given missing UBO or unverified directors, When verifyBusiness is called, Then PENDING_REVIEW decision is returned")
    void testVerifyBusiness_PendingReview() {
        // Given
        CorporateKybRequest request = new CorporateKybRequest(
                "biz-2", "REG-99999", "Unknown Offshore LLC", "BVI",
                null, false
        );

        // When
        CorporateKybDto dto = kybService.verifyBusiness(request);

        // Then
        assertThat(dto.decision()).isEqualTo(ComplianceDecision.PENDING_REVIEW);
        assertThat(dto.corporateRiskRating()).isEqualTo("MEDIUM");
        assertThat(dto.uboIdentified()).isFalse();
    }

    @Test
    @DisplayName("Given short or null registration number and blank UBO, When verifyBusiness is called, Then flags are false")
    void testVerifyBusiness_ShortRegAndBlankUbo() {
        CorporateKybRequest request1 = new CorporateKybRequest(
                "biz-short", "123", "Short Reg LLC", "USA", "   ", true
        );
        CorporateKybDto dto1 = kybService.verifyBusiness(request1);
        assertThat(dto1.registrationVerified()).isFalse();
        assertThat(dto1.uboIdentified()).isFalse();

        CorporateKybRequest request2 = new CorporateKybRequest(
                "biz-null", null, "Null Reg LLC", "USA", "", true
        );
        CorporateKybDto dto2 = kybService.verifyBusiness(request2);
        assertThat(dto2.registrationVerified()).isFalse();
        assertThat(dto2.uboIdentified()).isFalse();
    }

    @Test
    @DisplayName("Given verified registration and UBO but unverified directors, When verifyBusiness is called, Then decision is PENDING_REVIEW")
    void testVerifyBusiness_DirectorsNotVerified() {
        CorporateKybRequest request = new CorporateKybRequest(
                "biz-directors-unverified", "REG-12345", "Valid Reg and UBO Corp", "USA",
                "[{\"name\":\"Alice\",\"share\":60.0}]", false
        );
        CorporateKybDto dto = kybService.verifyBusiness(request);
        assertThat(dto.registrationVerified()).isTrue();
        assertThat(dto.uboIdentified()).isTrue();
        assertThat(dto.directorsVerified()).isFalse();
        assertThat(dto.decision()).isEqualTo(ComplianceDecision.PENDING_REVIEW);
    }

    @Test
    @DisplayName("Given existing business in repository, When verifyBusiness is called again, Then existing entity is updated")
    void testVerifyBusiness_UpdateExisting() {
        // Given
        CorporateKybEntity existing = new CorporateKybEntity();
        existing.setBusinessId("biz-update");
        existing.setLegalName("Old Name Corp");
        existing.setCompanyRegistrationNumber("REG-OLD");
        existing.setJurisdiction("USA");
        fakeRepo.save(existing);

        // When
        CorporateKybRequest updateRequest = new CorporateKybRequest(
                "biz-update", "REG-NEW-12345", "New Name Corp", "USA", "UBO", true
        );
        CorporateKybDto updated = kybService.verifyBusiness(updateRequest);

        // Then
        assertThat(updated.legalName()).isEqualTo("New Name Corp");
        assertThat(updated.companyRegistrationNumber()).isEqualTo("REG-NEW-12345");
    }

    @Test
    @DisplayName("Given existing business, When getBusinessKyb is called, Then DTO is returned")
    void testGetBusinessKyb_Found() {
        // Given
        CorporateKybEntity entity = new CorporateKybEntity();
        entity.setBusinessId("biz-found");
        entity.setLegalName("Found Corp");
        entity.setCompanyRegistrationNumber("REG-8888");
        entity.setJurisdiction("GBR");
        entity.setDecision(ComplianceDecision.APPROVED);
        fakeRepo.save(entity);

        // When
        CorporateKybDto dto = kybService.getBusinessKyb("biz-found");

        // Then
        assertThat(dto.legalName()).isEqualTo("Found Corp");
    }

    @Test
    @DisplayName("Given non-existing business, When getBusinessKyb is called, Then ResourceNotFoundException is thrown")
    void testGetBusinessKyb_NotFound() {
        assertThatThrownBy(() -> kybService.getBusinessKyb("biz-nonexistent"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Given entity with null updatedAt, When mapToDto is invoked via fake repo, Then default time is used")
    void testMapToDto_NullUpdatedAt() {
        fakeRepo.autoSetDates = false;
        CorporateKybRequest request = new CorporateKybRequest(
                "biz-null-time", "REG-55555", "Time Test Corp", "USA", "UBO", true
        );
        CorporateKybDto dto = kybService.verifyBusiness(request);
        assertThat(dto.updatedAt()).isNotNull();
    }

    // Zero-Mock In-Memory Fake Repository
    static class FakeCorporateKybRepository implements CorporateKybRepository {
        private final Map<String, CorporateKybEntity> storage = new HashMap<>();
        boolean autoSetDates = true;

        @Override
        public Optional<CorporateKybEntity> findByBusinessId(String businessId) {
            return Optional.ofNullable(storage.get(businessId));
        }

        @Override
        public <S extends CorporateKybEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId((long) storage.size() + 1);
            }
            if (autoSetDates) {
                if (entity.getCreatedAt() == null) {
                    entity.setCreatedAt(LocalDateTime.now());
                }
                entity.setUpdatedAt(LocalDateTime.now());
            } else {
                entity.setUpdatedAt(null);
            }
            storage.put(entity.getBusinessId(), entity);
            return entity;
        }

        @Override public Optional<CorporateKybEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<CorporateKybEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<CorporateKybEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(CorporateKybEntity entity) {}
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends CorporateKybEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends CorporateKybEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends CorporateKybEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<CorporateKybEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public CorporateKybEntity getOne(Long id) { return null; }
        @Override public CorporateKybEntity getById(Long id) { return null; }
        @Override public CorporateKybEntity getReferenceById(Long id) { return null; }
        @Override public <S extends CorporateKybEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends CorporateKybEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends CorporateKybEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends CorporateKybEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends CorporateKybEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends CorporateKybEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends CorporateKybEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends CorporateKybEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<CorporateKybEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<CorporateKybEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }
}
