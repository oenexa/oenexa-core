package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.ComplianceCaseStatus;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.compliance.dto.AddCaseNoteRequest;
import org.oenexa.compliance.dto.CaseTimelineEntryDto;
import org.oenexa.compliance.dto.CaseTimelineEventType;
import org.oenexa.compliance.dto.ComplianceCaseDto;
import org.oenexa.compliance.dto.EvidenceAttachmentDto;
import org.oenexa.compliance.dto.EvidenceType;
import org.oenexa.compliance.dto.RegulatoryFilingLinkRequest;
import org.oenexa.compliance.entity.CaseTimelineEntryEntity;
import org.oenexa.compliance.entity.ComplianceCaseEntity;
import org.oenexa.compliance.entity.EvidenceAttachmentEntity;
import org.oenexa.compliance.service.fake.ComplianceTestSecretHelper;
import org.oenexa.compliance.service.fake.FakeCaseRepositories.FakeCaseManagementEventPublisher;
import org.oenexa.compliance.service.fake.FakeCaseRepositories.FakeCaseTimelineEntryRepository;
import org.oenexa.compliance.service.fake.FakeCaseRepositories.FakeComplianceCaseRepository;
import org.oenexa.compliance.service.fake.FakeCaseRepositories.FakeEvidenceAttachmentRepository;
import org.oenexa.compliance.service.impl.CaseManagementServiceImpl;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CaseEvidenceAndTimelineTest {

    private FakeComplianceCaseRepository fakeCaseRepo;
    private FakeEvidenceAttachmentRepository fakeEvidenceRepo;
    private FakeCaseTimelineEntryRepository fakeTimelineRepo;
    private FakeCaseManagementEventPublisher fakePublisher;
    private CaseManagementServiceImpl caseService;

    @BeforeEach
    void setUp() {
        ComplianceTestSecretHelper.ensureTestSecret();
        fakeCaseRepo = new FakeComplianceCaseRepository();
        fakeEvidenceRepo = new FakeEvidenceAttachmentRepository();
        fakeTimelineRepo = new FakeCaseTimelineEntryRepository();
        fakePublisher = new FakeCaseManagementEventPublisher();
        caseService = new CaseManagementServiceImpl(
                fakeCaseRepo, fakeEvidenceRepo, fakeTimelineRepo, new CaseStateMachineEngine(), fakePublisher
        );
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
    @DisplayName("Given entity with null audit fields, When mapped, Then safe defaults applied")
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
}
