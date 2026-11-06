package org.oenexa.compliance.service;

import org.oenexa.compliance.dto.AddCaseNoteRequest;
import org.oenexa.compliance.dto.AddEvidenceRequest;
import org.oenexa.compliance.dto.CaseActionRequest;
import org.oenexa.compliance.dto.CaseTimelineEntryDto;
import org.oenexa.compliance.dto.ComplianceCaseDto;
import org.oenexa.compliance.dto.EvidenceAttachmentDto;
import org.oenexa.compliance.dto.RegulatoryFilingLinkRequest;

import java.util.List;

public interface CaseManagementService {
    ComplianceCaseDto createCase(String customerId, String priority, String reason);
    ComplianceCaseDto progressCase(CaseActionRequest request);
    ComplianceCaseDto getCase(String caseId);
    List<ComplianceCaseDto> getCasesByCustomer(String customerId);

    EvidenceAttachmentDto addEvidence(AddEvidenceRequest request);
    List<EvidenceAttachmentDto> getEvidenceByCase(String caseId);

    CaseTimelineEntryDto addCaseNote(AddCaseNoteRequest request);
    List<CaseTimelineEntryDto> getTimelineByCase(String caseId);

    ComplianceCaseDto linkRegulatoryFiling(RegulatoryFilingLinkRequest request);
}
