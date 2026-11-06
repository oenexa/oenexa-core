package org.oenexa.compliance.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.ComplianceCaseStatus;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.compliance.dto.AddCaseNoteRequest;
import org.oenexa.compliance.dto.AddEvidenceRequest;
import org.oenexa.compliance.dto.CaseActionRequest;
import org.oenexa.compliance.dto.CaseTimelineEntryDto;
import org.oenexa.compliance.dto.CaseTimelineEventType;
import org.oenexa.compliance.dto.ComplianceCaseDto;
import org.oenexa.compliance.dto.EvidenceAttachmentDto;
import org.oenexa.compliance.dto.EvidenceType;
import org.oenexa.compliance.dto.RegulatoryFilingLinkRequest;
import org.oenexa.compliance.service.CaseManagementService;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ComplianceCaseControllerTest {

    private FakeCaseManagementService fakeService;
    private ComplianceCaseController controller;

    @BeforeEach
    void setUp() {
        fakeService = new FakeCaseManagementService();
        controller = new ComplianceCaseController(fakeService);
    }

    @Test
    @DisplayName("Given valid parameters, When createCase called, Then success response returned")
    void testCreateCase() {
        ResponseEntity<ApiResponse<ComplianceCaseDto>> resp = controller.createCase("c-1", "HIGH", "Reason");
        assertThat(resp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(resp.getBody().getData().caseId()).isEqualTo("CASE-CTRL-1");
    }

    @Test
    @DisplayName("Given valid action request, When progressCase called, Then success response returned")
    void testProgressCase() {
        CaseActionRequest req = new CaseActionRequest("CASE-CTRL-1", ComplianceCaseStatus.ASSIGNED, "officer", null, null, null);
        ResponseEntity<ApiResponse<ComplianceCaseDto>> resp = controller.progressCase(req);
        assertThat(resp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(resp.getBody().getData().status()).isEqualTo(ComplianceCaseStatus.ASSIGNED);
    }

    @Test
    @DisplayName("Given case ID, When getCase called, Then case returned")
    void testGetCase() {
        ResponseEntity<ApiResponse<ComplianceCaseDto>> resp = controller.getCase("CASE-CTRL-1");
        assertThat(resp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(resp.getBody().getData().caseId()).isEqualTo("CASE-CTRL-1");
    }

    @Test
    @DisplayName("Given customer ID, When getCasesByCustomer called, Then list returned")
    void testGetCasesByCustomer() {
        ResponseEntity<ApiResponse<List<ComplianceCaseDto>>> resp = controller.getCasesByCustomer("c-1");
        assertThat(resp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(resp.getBody().getData()).hasSize(1);
    }

    @Test
    @DisplayName("Given evidence request, When addEvidence called, Then success response returned")
    void testAddEvidence() {
        AddEvidenceRequest req = new AddEvidenceRequest(
                "CASE-CTRL-1", "doc.pdf", EvidenceType.ID_DOCUMENT, "hash", 100L, "s3://uri", "off", "desc"
        );
        ResponseEntity<ApiResponse<EvidenceAttachmentDto>> resp = controller.addEvidence("CASE-CTRL-1", req);
        assertThat(resp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(resp.getBody().getData().attachmentId()).isEqualTo("EVD-CTRL-1");
    }

    @Test
    @DisplayName("Given case ID, When getEvidenceByCase called, Then list returned")
    void testGetEvidenceByCase() {
        ResponseEntity<ApiResponse<List<EvidenceAttachmentDto>>> resp = controller.getEvidenceByCase("CASE-CTRL-1");
        assertThat(resp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(resp.getBody().getData()).hasSize(1);
    }

    @Test
    @DisplayName("Given note request, When addCaseNote called, Then success response returned")
    void testAddCaseNote() {
        AddCaseNoteRequest req = new AddCaseNoteRequest("CASE-CTRL-1", "off", "Note");
        ResponseEntity<ApiResponse<CaseTimelineEntryDto>> resp = controller.addCaseNote("CASE-CTRL-1", req);
        assertThat(resp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(resp.getBody().getData().timelineId()).isEqualTo("TL-CTRL-1");
    }

    @Test
    @DisplayName("Given case ID, When getTimelineByCase called, Then list returned")
    void testGetTimelineByCase() {
        ResponseEntity<ApiResponse<List<CaseTimelineEntryDto>>> resp = controller.getTimelineByCase("CASE-CTRL-1");
        assertThat(resp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(resp.getBody().getData()).hasSize(1);
    }

    @Test
    @DisplayName("Given SAR link request, When linkRegulatoryFiling called, Then success response returned")
    void testLinkRegulatoryFiling() {
        RegulatoryFilingLinkRequest req = new RegulatoryFilingLinkRequest("CASE-CTRL-1", "SAR-100", "off", "Notes");
        ResponseEntity<ApiResponse<ComplianceCaseDto>> resp = controller.linkRegulatoryFiling("CASE-CTRL-1", req);
        assertThat(resp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(resp.getBody().getData().sarReference()).isEqualTo("SAR-100");
    }

    // --- Fake CaseManagementService ---

    public static class FakeCaseManagementService implements CaseManagementService {
        @Override
        public ComplianceCaseDto createCase(String customerId, String priority, String reason) {
            return new ComplianceCaseDto(
                    "CASE-CTRL-1", customerId, ComplianceCaseStatus.OPEN, null, priority, reason,
                    null, null, null, "FINCEN", "DRAFT", "SIG-1", 0, 0, LocalDateTime.now(), LocalDateTime.now()
            );
        }

        @Override
        public ComplianceCaseDto progressCase(CaseActionRequest request) {
            return new ComplianceCaseDto(
                    request.caseId(), "c-1", request.targetStatus(), request.assignedOfficer(), "HIGH", "Reason",
                    request.decision(), request.decisionNotes(), request.sarReference(), "FINCEN", "DRAFT",
                    "SIG-1", 0, 0, LocalDateTime.now(), LocalDateTime.now()
            );
        }

        @Override
        public ComplianceCaseDto getCase(String caseId) {
            return new ComplianceCaseDto(
                    caseId, "c-1", ComplianceCaseStatus.OPEN, null, "HIGH", "Reason",
                    null, null, null, "FINCEN", "DRAFT", "SIG-1", 0, 0, LocalDateTime.now(), LocalDateTime.now()
            );
        }

        @Override
        public List<ComplianceCaseDto> getCasesByCustomer(String customerId) {
            return List.of(getCase("CASE-CTRL-1"));
        }

        @Override
        public EvidenceAttachmentDto addEvidence(AddEvidenceRequest request) {
            return new EvidenceAttachmentDto(
                    "EVD-CTRL-1", request.caseId(), request.fileName(), request.fileType(),
                    request.fileHashSha256(), request.fileSizeBytes(), request.storageUri(),
                    request.uploaderOfficerId(), request.description(), "SIG-EVD", LocalDateTime.now()
            );
        }

        @Override
        public List<EvidenceAttachmentDto> getEvidenceByCase(String caseId) {
            return List.of(new EvidenceAttachmentDto(
                    "EVD-CTRL-1", caseId, "doc.pdf", EvidenceType.ID_DOCUMENT,
                    "hash", 100L, "s3://uri", "off", "desc", "SIG-EVD", LocalDateTime.now()
            ));
        }

        @Override
        public CaseTimelineEntryDto addCaseNote(AddCaseNoteRequest request) {
            return new CaseTimelineEntryDto(
                    "TL-CTRL-1", request.caseId(), CaseTimelineEventType.NOTE_ADDED,
                    request.officerId(), null, null, request.notes(), "SIG-TL", LocalDateTime.now()
            );
        }

        @Override
        public List<CaseTimelineEntryDto> getTimelineByCase(String caseId) {
            return List.of(new CaseTimelineEntryDto(
                    "TL-CTRL-1", caseId, CaseTimelineEventType.CASE_CREATED,
                    "SYSTEM", null, "OPEN", "Notes", "SIG-TL", LocalDateTime.now()
            ));
        }

        @Override
        public ComplianceCaseDto linkRegulatoryFiling(RegulatoryFilingLinkRequest request) {
            return new ComplianceCaseDto(
                    request.caseId(), "c-1", ComplianceCaseStatus.INVESTIGATING, "off", "HIGH", "Reason",
                    ComplianceDecision.REJECTED, "SAR linked", request.sarReference(),
                    request.regulatoryAgency(), request.filingStatus(), "SIG-SAR", 1, 1,
                    LocalDateTime.now(), LocalDateTime.now()
            );
        }
    }
}
