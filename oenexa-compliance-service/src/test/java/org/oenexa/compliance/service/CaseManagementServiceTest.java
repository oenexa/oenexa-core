package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.ComplianceCaseStatus;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.compliance.dto.CaseActionRequest;
import org.oenexa.compliance.dto.ComplianceCaseDto;
import org.oenexa.compliance.entity.ComplianceCaseEntity;
import org.oenexa.compliance.repository.ComplianceCaseRepository;
import org.oenexa.compliance.service.impl.CaseManagementServiceImpl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CaseManagementServiceTest {

    private FakeComplianceCaseRepository fakeRepo;
    private CaseManagementService caseService;

    @BeforeEach
    void setUp() {
        fakeRepo = new FakeComplianceCaseRepository();
        caseService = new CaseManagementServiceImpl(fakeRepo);
    }

    @Test
    @DisplayName("Given new case parameters, When createCase is called, Then case is initialized in OPEN status")
    void testCreateCase() {
        // When
        ComplianceCaseDto dto = caseService.createCase("cust-case-1", "HIGH", "Structuring alert triggered");

        // Then
        assertThat(dto.caseId()).startsWith("CASE-");
        assertThat(dto.status()).isEqualTo(ComplianceCaseStatus.OPEN);
        assertThat(dto.priority()).isEqualTo("HIGH");
        assertThat(dto.reason()).isEqualTo("Structuring alert triggered");
    }

    @Test
    @DisplayName("Given open case, When progressCase progresses through REVIEW to DECISION/CLOSED, Then state is updated")
    void testProgressCase_Lifecycle() {
        // Given
        ComplianceCaseEntity entity = new ComplianceCaseEntity();
        entity.setCaseId("CASE-FLOW");
        entity.setCustomerId("cust-flow");
        entity.setStatus(ComplianceCaseStatus.OPEN);
        fakeRepo.save(entity);

        // When: Assign
        CaseActionRequest assignRequest = new CaseActionRequest(
                "CASE-FLOW", ComplianceCaseStatus.ASSIGNED, "officer-alice", null, "Assigned for review", null
        );
        ComplianceCaseDto assignedDto = caseService.progressCase(assignRequest);
        assertThat(assignedDto.status()).isEqualTo(ComplianceCaseStatus.ASSIGNED);
        assertThat(assignedDto.assignedOfficer()).isEqualTo("officer-alice");

        // When: Close with Decision
        CaseActionRequest closeRequest = new CaseActionRequest(
                "CASE-FLOW", ComplianceCaseStatus.CLOSED, "officer-alice", ComplianceDecision.APPROVED, "No suspicious pattern detected", null
        );
        ComplianceCaseDto closedDto = caseService.progressCase(closeRequest);
        assertThat(closedDto.status()).isEqualTo(ComplianceCaseStatus.CLOSED);
        assertThat(closedDto.decision()).isEqualTo(ComplianceDecision.APPROVED);
    }

    @Test
    @DisplayName("Given non-existent case, When progressCase or getCase is called, Then ResourceNotFoundException is thrown")
    void testGetCase_NotFound() {
        assertThatThrownBy(() -> caseService.getCase("NON_EXISTENT"))
                .isInstanceOf(ResourceNotFoundException.class);

        CaseActionRequest request = new CaseActionRequest("NON_EXISTENT", ComplianceCaseStatus.REVIEW, null, null, null, null);
        assertThatThrownBy(() -> caseService.progressCase(request))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Given existing case, When getCase is called, Then case is returned")
    void testGetCase_Found() {
        // Given
        ComplianceCaseEntity entity = new ComplianceCaseEntity();
        entity.setCaseId("CASE-999");
        entity.setCustomerId("cust-999");
        entity.setStatus(ComplianceCaseStatus.INVESTIGATING);
        fakeRepo.save(entity);

        // When
        ComplianceCaseDto dto = caseService.getCase("CASE-999");

        // Then
        assertThat(dto.caseId()).isEqualTo("CASE-999");
        assertThat(dto.status()).isEqualTo(ComplianceCaseStatus.INVESTIGATING);
    }

    @Test
    @DisplayName("Given cases for customer, When getCasesByCustomer is called, Then list is returned")
    void testGetCasesByCustomer() {
        // Given
        ComplianceCaseEntity entity = new ComplianceCaseEntity();
        entity.setCaseId("CASE-A");
        entity.setCustomerId("cust-multi");
        fakeRepo.save(entity);

        // When
        List<ComplianceCaseDto> cases = caseService.getCasesByCustomer("cust-multi");

        // Then
        assertThat(cases).hasSize(1);
    }

    @Test
    @DisplayName("Given new case parameters with null priority, When createCase is called, Then priority defaults to MEDIUM")
    void testCreateCase_NullPriority() {
        ComplianceCaseDto dto = caseService.createCase("cust-default-prio", null, "Standard review");
        assertThat(dto.priority()).isEqualTo("MEDIUM");
    }

    @Test
    @DisplayName("Given case action with SAR reference and null optional fields, When progressCase is called, Then SAR reference is recorded")
    void testProgressCase_SarReferenceAndNullOptionals() {
        ComplianceCaseEntity entity = new ComplianceCaseEntity();
        entity.setCaseId("CASE-SAR");
        entity.setCustomerId("cust-sar");
        entity.setStatus(ComplianceCaseStatus.OPEN);
        fakeRepo.save(entity);

        CaseActionRequest request = new CaseActionRequest(
                "CASE-SAR", ComplianceCaseStatus.ESCALATED, null, null, null, "FINCEN-SAR-777"
        );
        ComplianceCaseDto updated = caseService.progressCase(request);
        assertThat(updated.status()).isEqualTo(ComplianceCaseStatus.ESCALATED);
        assertThat(updated.sarReference()).isEqualTo("FINCEN-SAR-777");
    }

    @Test
    @DisplayName("Given case with null timestamps, When getCase is called, Then default timestamps are assigned")
    void testGetCase_NullTimestamps() {
        fakeRepo.autoSetDates = false;
        ComplianceCaseEntity entity = new ComplianceCaseEntity();
        entity.setCaseId("CASE-NULL-DATES");
        entity.setCustomerId("cust-dates");
        entity.setStatus(ComplianceCaseStatus.OPEN);
        fakeRepo.save(entity);

        ComplianceCaseDto dto = caseService.getCase("CASE-NULL-DATES");
        assertThat(dto.createdAt()).isNotNull();
        assertThat(dto.updatedAt()).isNotNull();
    }

    // Zero-Mock In-Memory Fake Repository
    static class FakeComplianceCaseRepository implements ComplianceCaseRepository {
        private final Map<String, ComplianceCaseEntity> storage = new HashMap<>();
        boolean autoSetDates = true;

        @Override
        public Optional<ComplianceCaseEntity> findByCaseId(String caseId) {
            return Optional.ofNullable(storage.get(caseId));
        }

        @Override
        public List<ComplianceCaseEntity> findByCustomerId(String customerId) {
            return storage.values().stream()
                    .filter(c -> customerId.equals(c.getCustomerId()))
                    .toList();
        }

        @Override
        public List<ComplianceCaseEntity> findByStatus(ComplianceCaseStatus status) {
            return storage.values().stream()
                    .filter(c -> status == c.getStatus())
                    .toList();
        }

        @Override
        public <S extends ComplianceCaseEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId((long) storage.size() + 1);
            }
            if (autoSetDates) {
                if (entity.getCreatedAt() == null) {
                    entity.setCreatedAt(LocalDateTime.now());
                }
                entity.setUpdatedAt(LocalDateTime.now());
            }
            storage.put(entity.getCaseId(), entity);
            return entity;
        }

        @Override public Optional<ComplianceCaseEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<ComplianceCaseEntity> findAll() { return new ArrayList<>(storage.values()); }
        @Override public List<ComplianceCaseEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return storage.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(ComplianceCaseEntity entity) {}
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends ComplianceCaseEntity> entities) {}
        @Override public void deleteAll() { storage.clear(); }
        @Override public void flush() {}
        @Override public <S extends ComplianceCaseEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends ComplianceCaseEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<ComplianceCaseEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public ComplianceCaseEntity getOne(Long id) { return null; }
        @Override public ComplianceCaseEntity getById(Long id) { return null; }
        @Override public ComplianceCaseEntity getReferenceById(Long id) { return null; }
        @Override public <S extends ComplianceCaseEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends ComplianceCaseEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends ComplianceCaseEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends ComplianceCaseEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends ComplianceCaseEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends ComplianceCaseEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends ComplianceCaseEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends ComplianceCaseEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<ComplianceCaseEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<ComplianceCaseEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }
}
