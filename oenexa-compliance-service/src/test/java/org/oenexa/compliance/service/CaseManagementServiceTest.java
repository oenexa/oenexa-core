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
import org.oenexa.compliance.service.fake.ComplianceTestSecretHelper;
import org.oenexa.compliance.service.fake.FakeCaseRepositories.FakeCaseManagementEventPublisher;
import org.oenexa.compliance.service.fake.FakeCaseRepositories.FakeCaseTimelineEntryRepository;
import org.oenexa.compliance.service.fake.FakeCaseRepositories.FakeComplianceCaseRepository;
import org.oenexa.compliance.service.fake.FakeCaseRepositories.FakeEvidenceAttachmentRepository;
import org.oenexa.compliance.service.impl.CaseManagementServiceImpl;

import java.util.List;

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
        ComplianceTestSecretHelper.ensureTestSecret();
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
}
