package org.oenexa.compliance.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.compliance.dto.AddCaseNoteRequest;
import org.oenexa.compliance.dto.AddEvidenceRequest;
import org.oenexa.compliance.dto.CaseActionRequest;
import org.oenexa.compliance.dto.CaseTimelineEntryDto;
import org.oenexa.compliance.dto.ComplianceCaseDto;
import org.oenexa.compliance.dto.EvidenceAttachmentDto;
import org.oenexa.compliance.dto.RegulatoryFilingLinkRequest;
import org.oenexa.compliance.service.CaseManagementService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/compliance/cases")
@RequiredArgsConstructor
public class ComplianceCaseController {

    private final CaseManagementService caseManagementService;

    @PostMapping
    public ResponseEntity<ApiResponse<ComplianceCaseDto>> createCase(
            @RequestParam String customerId,
            @RequestParam(defaultValue = "MEDIUM") String priority,
            @RequestParam String reason) {
        ComplianceCaseDto dto = caseManagementService.createCase(customerId, priority, reason);
        return ResponseEntity.ok(ApiResponse.success("Compliance case created", dto));
    }

    @PutMapping("/action")
    public ResponseEntity<ApiResponse<ComplianceCaseDto>> progressCase(
            @Valid @RequestBody CaseActionRequest request) {
        ComplianceCaseDto dto = caseManagementService.progressCase(request);
        return ResponseEntity.ok(ApiResponse.success("Compliance case updated", dto));
    }

    @GetMapping("/{caseId}")
    public ResponseEntity<ApiResponse<ComplianceCaseDto>> getCase(
            @PathVariable String caseId) {
        ComplianceCaseDto dto = caseManagementService.getCase(caseId);
        return ResponseEntity.ok(ApiResponse.success("Compliance case retrieved", dto));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<ApiResponse<List<ComplianceCaseDto>>> getCasesByCustomer(
            @PathVariable String customerId) {
        List<ComplianceCaseDto> cases = caseManagementService.getCasesByCustomer(customerId);
        return ResponseEntity.ok(ApiResponse.success("Customer compliance cases retrieved", cases));
    }

    @PostMapping("/{caseId}/evidence")
    public ResponseEntity<ApiResponse<EvidenceAttachmentDto>> addEvidence(
            @PathVariable String caseId,
            @Valid @RequestBody AddEvidenceRequest request) {
        EvidenceAttachmentDto dto = caseManagementService.addEvidence(request);
        return ResponseEntity.ok(ApiResponse.success("Evidence attached to case locker", dto));
    }

    @GetMapping("/{caseId}/evidence")
    public ResponseEntity<ApiResponse<List<EvidenceAttachmentDto>>> getEvidenceByCase(
            @PathVariable String caseId) {
        List<EvidenceAttachmentDto> evidence = caseManagementService.getEvidenceByCase(caseId);
        return ResponseEntity.ok(ApiResponse.success("Case evidence retrieved", evidence));
    }

    @PostMapping("/{caseId}/note")
    public ResponseEntity<ApiResponse<CaseTimelineEntryDto>> addCaseNote(
            @PathVariable String caseId,
            @Valid @RequestBody AddCaseNoteRequest request) {
        CaseTimelineEntryDto dto = caseManagementService.addCaseNote(request);
        return ResponseEntity.ok(ApiResponse.success("Case note added to timeline", dto));
    }

    @GetMapping("/{caseId}/timeline")
    public ResponseEntity<ApiResponse<List<CaseTimelineEntryDto>>> getTimelineByCase(
            @PathVariable String caseId) {
        List<CaseTimelineEntryDto> timeline = caseManagementService.getTimelineByCase(caseId);
        return ResponseEntity.ok(ApiResponse.success("Case timeline reconstructed", timeline));
    }

    @PostMapping("/{caseId}/link-sar")
    public ResponseEntity<ApiResponse<ComplianceCaseDto>> linkRegulatoryFiling(
            @PathVariable String caseId,
            @Valid @RequestBody RegulatoryFilingLinkRequest request) {
        ComplianceCaseDto dto = caseManagementService.linkRegulatoryFiling(request);
        return ResponseEntity.ok(ApiResponse.success("Regulatory filing linked to case", dto));
    }
}
