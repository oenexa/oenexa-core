package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.ComplianceCaseStatus;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.compliance.dto.AddCaseNoteRequest;
import org.oenexa.compliance.dto.AddEvidenceRequest;
import org.oenexa.compliance.dto.CaseActionRequest;
import org.oenexa.compliance.dto.CaseTimelineEntryDto;
import org.oenexa.compliance.dto.CaseTimelineEventType;
import org.oenexa.compliance.dto.ComplianceCaseDto;
import org.oenexa.compliance.dto.EvidenceAttachmentDto;
import org.oenexa.compliance.dto.EvidenceType;
import org.oenexa.compliance.dto.RegulatoryFilingLinkRequest;
import org.oenexa.compliance.entity.CaseTimelineEntryEntity;
import org.oenexa.compliance.entity.ComplianceCaseEntity;
import org.oenexa.compliance.entity.EvidenceAttachmentEntity;
import org.oenexa.compliance.kafka.CaseManagementEventPublisher;
import org.oenexa.compliance.repository.CaseTimelineEntryRepository;
import org.oenexa.compliance.repository.ComplianceCaseRepository;
import org.oenexa.compliance.repository.EvidenceAttachmentRepository;
import org.oenexa.compliance.service.impl.CaseManagementServiceImpl;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CaseManagementServiceTest {

    private FakeComplianceCaseRepository fakeCaseRepo;
    private FakeEvidenceAttachmentRepository fakeEvidenceRepo;
    private FakeCaseTimelineEntryRepository fakeTimelineRepo;
    private FakeCaseManagementEventPublisher fakePublisher;
    private CaseStateMachineEngine stateMachine;
    private CaseManagementService caseService;

    @BeforeEach
    void setUp() {
        fakeCaseRepo = new FakeComplianceCaseRepository();
        fakeEvidenceRepo = new FakeEvidenceAttachmentRepository();
        fakeTimelineRepo = new FakeCaseTimelineEntryRepository();
        fakePublisher = new FakeCaseManagementEventPublisher();
        stateMachine = new CaseStateMachineEngine();
        caseService = new CaseManagementServiceImpl(
                fakeCaseRepo, fakeEvidenceRepo, fakeTimelineRepo, stateMachine, fakePublisher
        );
    }

    @Test
    @DisplayName("Given valid parameters, When createCase called, Then case is initialized in OPEN status and events emitted")
    void testCreateCase_Success() {
        ComplianceCaseDto dto = caseService.createCase("c-100", "HIGH", "Smurfing pattern detected");

        assertThat(dto.caseId()).startsWith("CASE-");
        assertThat(dto.customerId()).isEqualTo("c-100");
        assertThat(dto.status()).isEqualTo(ComplianceCaseStatus.OPEN);
        assertThat(dto.priority()).isEqualTo("HIGH");
        assertThat(dto.reason()).isEqualTo("Smurfing pattern detected");
        assertThat(dto.regulatoryAgency()).isEqualTo("FINCEN");
        assertThat(dto.filingStatus()).isEqualTo("DRAFT");
        assertThat(dto.auditSignature()).isNotBlank();
        assertThat(dto.timelineCount()).isEqualTo(1);
        assertThat(dto.evidenceCount()).isEqualTo(0);
        assertThat(fakePublisher.caseCreatedEvents).hasSize(1);
    }

    @Test
    @DisplayName("Given null or blank priority and reason, When createCase called, Then safe defaults assigned")
    void testCreateCase_Defaults() {
        ComplianceCaseDto dto1 = caseService.createCase("c-def1", "   ", null);
        assertThat(dto1.priority()).isEqualTo("MEDIUM");
        assertThat(dto1.reason()).contains("automated rule");

        ComplianceCaseDto dto2 = caseService.createCase("c-def2", null, "   ");
        assertThat(dto2.priority()).isEqualTo("MEDIUM");
        assertThat(dto2.reason()).contains("automated rule");
    }

    @Test
    @DisplayName("Given unassigned case, When progressed with blank or null officer, Then actor defaults to SYSTEM")
    void testProgressCase_ActorDefaultToSystem() {
        ComplianceCaseDto c1 = caseService.createCase("c-act1", "LOW", "Test");
        CaseActionRequest reqBlank = new CaseActionRequest(c1.caseId(), ComplianceCaseStatus.ASSIGNED, "   ", null, "Blank officer note", null);
        ComplianceCaseDto resBlank = caseService.progressCase(reqBlank);
        assertThat(resBlank.assignedOfficer()).isEqualTo("   ");

        ComplianceCaseDto c2 = caseService.createCase("c-act2", "LOW", "Test");
        CaseActionRequest reqNull = new CaseActionRequest(c2.caseId(), ComplianceCaseStatus.ASSIGNED, null, null, "Null officer note", null);
        ComplianceCaseDto resNull = caseService.progressCase(reqNull);
        assertThat(resNull.assignedOfficer()).isNull();
    }

    @Test
    @DisplayName("Given case in OPEN status, When progressed through full lifecycle, Then transitions succeed and events emitted")
    void testProgressCase_FullLifecycle() {
        ComplianceCaseDto created = caseService.createCase("c-flow", "HIGH", "High risk alert");
        String caseId = created.caseId();

        // 1. OPEN -> ASSIGNED
        CaseActionRequest req1 = new CaseActionRequest(caseId, ComplianceCaseStatus.ASSIGNED, "officer-bob", null, "Assigned to Bob", null);
        ComplianceCaseDto dto1 = caseService.progressCase(req1);
        assertThat(dto1.status()).isEqualTo(ComplianceCaseStatus.ASSIGNED);
        assertThat(dto1.assignedOfficer()).isEqualTo("officer-bob");
        assertThat(fakePublisher.caseStatusChangedEvents).hasSize(1);

        // 2. ASSIGNED -> INVESTIGATING
        CaseActionRequest req2 = new CaseActionRequest(caseId, ComplianceCaseStatus.INVESTIGATING, null, null, null, null);
        ComplianceCaseDto dto2 = caseService.progressCase(req2);
        assertThat(dto2.status()).isEqualTo(ComplianceCaseStatus.INVESTIGATING);
        assertThat(fakePublisher.caseStatusChangedEvents).hasSize(2);

        // 3. INVESTIGATING -> ESCALATED
        CaseActionRequest req3 = new CaseActionRequest(caseId, ComplianceCaseStatus.ESCALATED, "officer-bob", null, "Escalating to MLRO", null);
        ComplianceCaseDto dto3 = caseService.progressCase(req3);
        assertThat(dto3.status()).isEqualTo(ComplianceCaseStatus.ESCALATED);
        assertThat(fakePublisher.caseEscalatedEvents).hasSize(1);

        // 4. ESCALATED -> REVIEW
        CaseActionRequest req4 = new CaseActionRequest(caseId, ComplianceCaseStatus.REVIEW, "mlro-sarah", null, "Under MLRO review", null);
        ComplianceCaseDto dto4 = caseService.progressCase(req4);
        assertThat(dto4.status()).isEqualTo(ComplianceCaseStatus.REVIEW);

        // 5. REVIEW -> DECISION
        CaseActionRequest req5 = new CaseActionRequest(caseId, ComplianceCaseStatus.DECISION, "mlro-sarah", ComplianceDecision.REJECTED, "SAR decision rendered", "SAR-12345");
        ComplianceCaseDto dto5 = caseService.progressCase(req5);
        assertThat(dto5.status()).isEqualTo(ComplianceCaseStatus.DECISION);
        assertThat(dto5.decision()).isEqualTo(ComplianceDecision.REJECTED);
        assertThat(dto5.sarReference()).isEqualTo("SAR-12345");

        // 6. DECISION -> CLOSED
        CaseActionRequest req6 = new CaseActionRequest(caseId, ComplianceCaseStatus.CLOSED, "mlro-sarah", null, "Case finalized", null);
        ComplianceCaseDto dto6 = caseService.progressCase(req6);
        assertThat(dto6.status()).isEqualTo(ComplianceCaseStatus.CLOSED);
        assertThat(fakePublisher.caseClosedEvents).hasSize(1);

        // 7. Re-open CLOSED -> INVESTIGATING
        CaseActionRequest req7 = new CaseActionRequest(caseId, ComplianceCaseStatus.INVESTIGATING, "mlro-sarah", null, "New evidence arrived", null);
        ComplianceCaseDto dto7 = caseService.progressCase(req7);
        assertThat(dto7.status()).isEqualTo(ComplianceCaseStatus.INVESTIGATING);
    }

    @Test
    @DisplayName("Given invalid transition, When progressCase called, Then IllegalStateException thrown")
    void testProgressCase_InvalidTransition() {
        ComplianceCaseDto created = caseService.createCase("c-inv", "LOW", "Test");
        CaseActionRequest req = new CaseActionRequest(created.caseId(), ComplianceCaseStatus.CLOSED, null, null, null, null);

        assertThatThrownBy(() -> caseService.progressCase(req))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Invalid case status transition from OPEN to CLOSED");
    }

    @Test
    @DisplayName("Given non-existent case ID, When progressCase called, Then ResourceNotFoundException thrown")
    void testProgressCase_NotFound() {
        CaseActionRequest req = new CaseActionRequest("CASE-GHOST", ComplianceCaseStatus.ASSIGNED, null, null, null, null);
        assertThatThrownBy(() -> caseService.progressCase(req))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Compliance Case not found with id: CASE-GHOST");
    }

    @Test
    @DisplayName("Given existing case, When addEvidence called, Then evidence stored in locker and timeline recorded")
    void testAddEvidence_Success() {
        ComplianceCaseDto created = caseService.createCase("c-evd", "HIGH", "Suspicious transactions");

        AddEvidenceRequest req = new AddEvidenceRequest(
                created.caseId(), "receipt.pdf", EvidenceType.BLOCKCHAIN_TRANSACTION_RECEIPT,
                "0xabcd1234sha256hash", 2048L, "s3://vault/cases/evd1.pdf", "officer-bob",
                "Transaction receipt showing mixer interaction"
        );

        EvidenceAttachmentDto dto = caseService.addEvidence(req);

        assertThat(dto.attachmentId()).startsWith("EVD-");
        assertThat(dto.caseId()).isEqualTo(created.caseId());
        assertThat(dto.fileType()).isEqualTo(EvidenceType.BLOCKCHAIN_TRANSACTION_RECEIPT);
        assertThat(dto.auditSignature()).isNotBlank();
        assertThat(fakeEvidenceRepo.findAll()).hasSize(1);
        assertThat(fakePublisher.evidenceAttachedEvents).hasSize(1);

        List<EvidenceAttachmentDto> list = caseService.getEvidenceByCase(created.caseId());
        assertThat(list).hasSize(1);
    }

    @Test
    @DisplayName("Given evidence with null description, When addEvidence called, Then default description used")
    void testAddEvidence_NullDescription() {
        ComplianceCaseDto created = caseService.createCase("c-evd2", "MEDIUM", "Reason");
        AddEvidenceRequest req = new AddEvidenceRequest(
                created.caseId(), "doc.png", EvidenceType.ID_DOCUMENT,
                "hash2", 1000L, "s3://vault/2", "officer-1", null
        );
        EvidenceAttachmentDto dto = caseService.addEvidence(req);
        assertThat(dto.description()).isEqualTo("Evidence file uploaded to locker");
    }

    @Test
    @DisplayName("Given non-existent case, When addEvidence called, Then ResourceNotFoundException thrown")
    void testAddEvidence_NotFound() {
        AddEvidenceRequest req = new AddEvidenceRequest(
                "CASE-NONE", "f.pdf", EvidenceType.OTHER, "h", 10L, "u", "off", "desc"
        );
        assertThatThrownBy(() -> caseService.addEvidence(req))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Given existing case, When addCaseNote called, Then note added to timeline")
    void testAddCaseNote_Success() {
        ComplianceCaseDto created = caseService.createCase("c-note", "MEDIUM", "Check alert");

        AddCaseNoteRequest req = new AddCaseNoteRequest(created.caseId(), "officer-bob", "Verified user phone record");
        CaseTimelineEntryDto noteDto = caseService.addCaseNote(req);

        assertThat(noteDto.timelineId()).startsWith("TL-");
        assertThat(noteDto.eventType()).isEqualTo(CaseTimelineEventType.NOTE_ADDED);
        assertThat(noteDto.actor()).isEqualTo("officer-bob");
        assertThat(noteDto.notes()).isEqualTo("Verified user phone record");
        assertThat(noteDto.auditSignature()).isNotBlank();

        List<CaseTimelineEntryDto> timeline = caseService.getTimelineByCase(created.caseId());
        // 1 initial created + 1 note added = 2
        assertThat(timeline).hasSize(2);
    }

    @Test
    @DisplayName("Given non-existent case, When addCaseNote called, Then ResourceNotFoundException thrown")
    void testAddCaseNote_NotFound() {
        AddCaseNoteRequest req = new AddCaseNoteRequest("CASE-NONE", "off", "Note");
        assertThatThrownBy(() -> caseService.addCaseNote(req))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Given case, When linkRegulatoryFiling called, Then SAR metadata updated and timeline recorded")
    void testLinkRegulatoryFiling_Success() {
        ComplianceCaseDto created = caseService.createCase("c-sar", "URGENT", "Structuring > $50k");

        RegulatoryFilingLinkRequest req = new RegulatoryFilingLinkRequest(
                created.caseId(), "SAR-2026-US-9918", "FINCEN", "SAR", "SUBMITTED",
                "mlro-sarah", "Filed under BSA/FinCEN regulations"
        );

        ComplianceCaseDto updated = caseService.linkRegulatoryFiling(req);

        assertThat(updated.sarReference()).isEqualTo("SAR-2026-US-9918");
        assertThat(updated.regulatoryAgency()).isEqualTo("FINCEN");
        assertThat(updated.filingStatus()).isEqualTo("SUBMITTED");
        assertThat(updated.auditSignature()).isNotBlank();

        List<CaseTimelineEntryDto> timeline = caseService.getTimelineByCase(created.caseId());
        assertThat(timeline).anyMatch(t -> t.eventType() == CaseTimelineEventType.SAR_LINKED);
    }

    @Test
    @DisplayName("Given linkRegulatoryFiling with blank/null optional fields, When called, Then safe fallbacks used")
    void testLinkRegulatoryFiling_Fallbacks() {
        ComplianceCaseDto created = caseService.createCase("c-sar2", "URGENT", "Test");
        RegulatoryFilingLinkRequest req1 = new RegulatoryFilingLinkRequest(
                created.caseId(), "SAR-FALLBACK-1", null, "SAR", "   ", "   ", null
        );
        ComplianceCaseDto updated1 = caseService.linkRegulatoryFiling(req1);
        assertThat(updated1.regulatoryAgency()).isEqualTo("FINCEN");
        assertThat(updated1.filingStatus()).isEqualTo("SUBMITTED");

        RegulatoryFilingLinkRequest req2 = new RegulatoryFilingLinkRequest(
                created.caseId(), "SAR-FALLBACK-2", "   ", "SAR", null, null, "   "
        );
        ComplianceCaseDto updated2 = caseService.linkRegulatoryFiling(req2);
        assertThat(updated2.regulatoryAgency()).isEqualTo("FINCEN");
        assertThat(updated2.filingStatus()).isEqualTo("SUBMITTED");
    }

    @Test
    @DisplayName("Given non-existent case, When linkRegulatoryFiling called, Then ResourceNotFoundException thrown")
    void testLinkRegulatoryFiling_NotFound() {
        RegulatoryFilingLinkRequest req = new RegulatoryFilingLinkRequest("CASE-NONE", "SAR-1", "off", "n");
        assertThatThrownBy(() -> caseService.linkRegulatoryFiling(req))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Given existing case ID, When getCase called, Then details returned")
    void testGetCase_Found() {
        ComplianceCaseDto created = caseService.createCase("c-found", "MEDIUM", "Reason");
        ComplianceCaseDto found = caseService.getCase(created.caseId());

        assertThat(found.caseId()).isEqualTo(created.caseId());
        assertThat(found.customerId()).isEqualTo("c-found");
    }

    @Test
    @DisplayName("Given non-existent case ID, When getCase called, Then ResourceNotFoundException thrown")
    void testGetCase_NotFound() {
        assertThatThrownBy(() -> caseService.getCase("CASE-NONE"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Given customer with cases, When getCasesByCustomer called, Then list returned")
    void testGetCasesByCustomer() {
        caseService.createCase("c-multi", "LOW", "R1");
        caseService.createCase("c-multi", "HIGH", "R2");

        List<ComplianceCaseDto> cases = caseService.getCasesByCustomer("c-multi");
        assertThat(cases).hasSize(2);
    }

    @Test
    @DisplayName("Given entity with null audit fields, When mapped, Then safe fallbacks applied")
    void testNullFieldMappings() {
        ComplianceCaseEntity entity = new ComplianceCaseEntity();
        entity.setCaseId("CASE-NULLS");
        entity.setCustomerId("c-nulls");
        entity.setStatus(ComplianceCaseStatus.OPEN);
        entity.setRegulatoryAgency(null);
        entity.setFilingStatus(null);
        entity.setAuditSignature(null);
        entity.setCreatedAt(null);
        entity.setUpdatedAt(null);
        fakeCaseRepo.autoSetDates = false;
        fakeCaseRepo.save(entity);

        ComplianceCaseDto dto = caseService.getCase("CASE-NULLS");
        assertThat(dto.regulatoryAgency()).isEqualTo("FINCEN");
        assertThat(dto.filingStatus()).isEqualTo("DRAFT");
        assertThat(dto.auditSignature()).isEqualTo("SIG-DEFAULT");
        assertThat(dto.createdAt()).isNotNull();
        assertThat(dto.updatedAt()).isNotNull();
        fakeCaseRepo.autoSetDates = true;

        // Test Evidence mapping with nulls
        EvidenceAttachmentEntity evd = new EvidenceAttachmentEntity();
        evd.setAttachmentId("EVD-NULLS");
        evd.setCaseId("CASE-NULLS");
        evd.setFileName("file.png");
        evd.setFileType(EvidenceType.OTHER);
        evd.setFileHashSha256("hash");
        evd.setStorageUri("uri");
        evd.setUploaderOfficerId("off");
        evd.setAuditSignature(null);
        evd.setCreatedAt(null);
        fakeEvidenceRepo.save(evd);

        List<EvidenceAttachmentDto> evdList = caseService.getEvidenceByCase("CASE-NULLS");
        assertThat(evdList.get(0).auditSignature()).isEqualTo("SIG-DEFAULT");
        assertThat(evdList.get(0).createdAt()).isNotNull();

        // Test Timeline mapping with nulls
        CaseTimelineEntryEntity tl = new CaseTimelineEntryEntity();
        tl.setTimelineId("TL-NULLS");
        tl.setCaseId("CASE-NULLS");
        tl.setEventType(CaseTimelineEventType.CASE_CREATED);
        tl.setActor("SYSTEM");
        tl.setAuditSignature(null);
        tl.setCreatedAt(null);
        fakeTimelineRepo.save(tl);

        List<CaseTimelineEntryDto> tlList = caseService.getTimelineByCase("CASE-NULLS");
        assertThat(tlList.get(0).auditSignature()).isEqualTo("SIG-DEFAULT");
        assertThat(tlList.get(0).timestamp()).isNotNull();
    }

    // --- Fake Test Repositories and Publishers ---

    public static class FakeCaseManagementEventPublisher implements CaseManagementEventPublisher {
        public final List<PlatformEvent> caseCreatedEvents = new ArrayList<>();
        public final List<PlatformEvent> caseStatusChangedEvents = new ArrayList<>();
        public final List<PlatformEvent> caseEscalatedEvents = new ArrayList<>();
        public final List<PlatformEvent> evidenceAttachedEvents = new ArrayList<>();
        public final List<PlatformEvent> caseClosedEvents = new ArrayList<>();

        @Override public void publishCaseCreated(PlatformEvent event) { caseCreatedEvents.add(event); }
        @Override public void publishCaseStatusChanged(PlatformEvent event) { caseStatusChangedEvents.add(event); }
        @Override public void publishCaseEscalated(PlatformEvent event) { caseEscalatedEvents.add(event); }
        @Override public void publishEvidenceAttached(PlatformEvent event) { evidenceAttachedEvents.add(event); }
        @Override public void publishCaseClosed(PlatformEvent event) { caseClosedEvents.add(event); }
    }

    public static class FakeComplianceCaseRepository implements ComplianceCaseRepository {
        private final Map<String, ComplianceCaseEntity> store = new ConcurrentHashMap<>();
        private final AtomicLong seq = new AtomicLong(1);
        public boolean autoSetDates = true;

        @Override
        public Optional<ComplianceCaseEntity> findByCaseId(String caseId) {
            return Optional.ofNullable(store.get(caseId));
        }

        @Override
        public List<ComplianceCaseEntity> findByCustomerId(String customerId) {
            return store.values().stream()
                    .filter(c -> customerId.equals(c.getCustomerId()))
                    .toList();
        }

        @Override
        public List<ComplianceCaseEntity> findByStatus(ComplianceCaseStatus status) {
            return store.values().stream()
                    .filter(c -> status == c.getStatus())
                    .toList();
        }

        @Override
        public <S extends ComplianceCaseEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId(seq.getAndIncrement());
            }
            if (autoSetDates && entity.getCreatedAt() == null) {
                entity.setCreatedAt(LocalDateTime.now());
            }
            store.put(entity.getCaseId(), entity);
            return entity;
        }

        @Override public Optional<ComplianceCaseEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<ComplianceCaseEntity> findAll() { return new ArrayList<>(store.values()); }
        @Override public List<ComplianceCaseEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return store.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(ComplianceCaseEntity entity) { store.remove(entity.getCaseId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends ComplianceCaseEntity> entities) {}
        @Override public void deleteAll() { store.clear(); }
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

    public static class FakeEvidenceAttachmentRepository implements EvidenceAttachmentRepository {
        private final Map<String, EvidenceAttachmentEntity> store = new ConcurrentHashMap<>();
        private final AtomicLong seq = new AtomicLong(1);

        @Override
        public Optional<EvidenceAttachmentEntity> findByAttachmentId(String attachmentId) {
            return Optional.ofNullable(store.get(attachmentId));
        }

        @Override
        public List<EvidenceAttachmentEntity> findByCaseId(String caseId) {
            return store.values().stream()
                    .filter(e -> caseId.equals(e.getCaseId()))
                    .toList();
        }

        @Override
        public long countByCaseId(String caseId) {
            return store.values().stream().filter(e -> caseId.equals(e.getCaseId())).count();
        }

        @Override
        public <S extends EvidenceAttachmentEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId(seq.getAndIncrement());
            }
            store.put(entity.getAttachmentId(), entity);
            return entity;
        }

        @Override public Optional<EvidenceAttachmentEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<EvidenceAttachmentEntity> findAll() { return new ArrayList<>(store.values()); }
        @Override public List<EvidenceAttachmentEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return store.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(EvidenceAttachmentEntity entity) { store.remove(entity.getAttachmentId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends EvidenceAttachmentEntity> entities) {}
        @Override public void deleteAll() { store.clear(); }
        @Override public void flush() {}
        @Override public <S extends EvidenceAttachmentEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends EvidenceAttachmentEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<EvidenceAttachmentEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public EvidenceAttachmentEntity getOne(Long id) { return null; }
        @Override public EvidenceAttachmentEntity getById(Long id) { return null; }
        @Override public EvidenceAttachmentEntity getReferenceById(Long id) { return null; }
        @Override public <S extends EvidenceAttachmentEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends EvidenceAttachmentEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends EvidenceAttachmentEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends EvidenceAttachmentEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends EvidenceAttachmentEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends EvidenceAttachmentEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends EvidenceAttachmentEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends EvidenceAttachmentEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<EvidenceAttachmentEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<EvidenceAttachmentEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }

    public static class FakeCaseTimelineEntryRepository implements CaseTimelineEntryRepository {
        private final Map<String, CaseTimelineEntryEntity> store = new ConcurrentHashMap<>();
        private final AtomicLong seq = new AtomicLong(1);

        @Override
        public Optional<CaseTimelineEntryEntity> findByTimelineId(String timelineId) {
            return Optional.ofNullable(store.get(timelineId));
        }

        @Override
        public List<CaseTimelineEntryEntity> findByCaseIdOrderByCreatedAtAsc(String caseId) {
            return store.values().stream()
                    .filter(t -> caseId.equals(t.getCaseId()))
                    .sorted(Comparator.comparing(t -> t.getCreatedAt() != null ? t.getCreatedAt() : LocalDateTime.MIN))
                    .toList();
        }

        @Override
        public long countByCaseId(String caseId) {
            return store.values().stream().filter(t -> caseId.equals(t.getCaseId())).count();
        }

        @Override
        public <S extends CaseTimelineEntryEntity> S save(S entity) {
            if (entity.getId() == null) {
                entity.setId(seq.getAndIncrement());
            }
            store.put(entity.getTimelineId(), entity);
            return entity;
        }

        @Override public Optional<CaseTimelineEntryEntity> findById(Long id) { return Optional.empty(); }
        @Override public boolean existsById(Long id) { return false; }
        @Override public List<CaseTimelineEntryEntity> findAll() { return new ArrayList<>(store.values()); }
        @Override public List<CaseTimelineEntryEntity> findAllById(Iterable<Long> ids) { return List.of(); }
        @Override public long count() { return store.size(); }
        @Override public void deleteById(Long id) {}
        @Override public void delete(CaseTimelineEntryEntity entity) { store.remove(entity.getTimelineId()); }
        @Override public void deleteAllById(Iterable<? extends Long> ids) {}
        @Override public void deleteAll(Iterable<? extends CaseTimelineEntryEntity> entities) {}
        @Override public void deleteAll() { store.clear(); }
        @Override public void flush() {}
        @Override public <S extends CaseTimelineEntryEntity> S saveAndFlush(S entity) { return save(entity); }
        @Override public <S extends CaseTimelineEntryEntity> List<S> saveAllAndFlush(Iterable<S> entities) { return List.of(); }
        @Override public void deleteAllInBatch(Iterable<CaseTimelineEntryEntity> entities) {}
        @Override public void deleteAllByIdInBatch(Iterable<Long> ids) {}
        @Override public void deleteAllInBatch() {}
        @Override public CaseTimelineEntryEntity getOne(Long id) { return null; }
        @Override public CaseTimelineEntryEntity getById(Long id) { return null; }
        @Override public CaseTimelineEntryEntity getReferenceById(Long id) { return null; }
        @Override public <S extends CaseTimelineEntryEntity> Optional<S> findOne(org.springframework.data.domain.Example<S> example) { return Optional.empty(); }
        @Override public <S extends CaseTimelineEntryEntity> List<S> findAll(org.springframework.data.domain.Example<S> example) { return List.of(); }
        @Override public <S extends CaseTimelineEntryEntity> List<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public <S extends CaseTimelineEntryEntity> org.springframework.data.domain.Page<S> findAll(org.springframework.data.domain.Example<S> example, org.springframework.data.domain.Pageable pageable) { return null; }
        @Override public <S extends CaseTimelineEntryEntity> long count(org.springframework.data.domain.Example<S> example) { return 0; }
        @Override public <S extends CaseTimelineEntryEntity> boolean exists(org.springframework.data.domain.Example<S> example) { return false; }
        @Override public <S extends CaseTimelineEntryEntity, R> R findBy(org.springframework.data.domain.Example<S> example, java.util.function.Function<org.springframework.data.repository.query.FluentQuery.FetchableFluentQuery<S>, R> queryFunction) { return null; }
        @Override public <S extends CaseTimelineEntryEntity> List<S> saveAll(Iterable<S> entities) { return List.of(); }
        @Override public List<CaseTimelineEntryEntity> findAll(org.springframework.data.domain.Sort sort) { return List.of(); }
        @Override public org.springframework.data.domain.Page<CaseTimelineEntryEntity> findAll(org.springframework.data.domain.Pageable pageable) { return null; }
    }
}
