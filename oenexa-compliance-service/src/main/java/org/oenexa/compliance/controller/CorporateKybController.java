package org.oenexa.compliance.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.compliance.dto.CorporateDocumentDto;
import org.oenexa.compliance.dto.CorporateKybDto;
import org.oenexa.compliance.dto.CorporateKybRequest;
import org.oenexa.compliance.dto.CorporateOfficerDto;
import org.oenexa.compliance.dto.CorporateShareholderDto;
import org.oenexa.compliance.dto.CorporateTreeSummaryDto;
import org.oenexa.compliance.service.CorporateKybService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/compliance/kyb")
@RequiredArgsConstructor
public class CorporateKybController {

    private final CorporateKybService corporateKybService;

    @PostMapping("/verify")
    public ResponseEntity<ApiResponse<CorporateKybDto>> verifyBusiness(
            @Valid @RequestBody CorporateKybRequest request) {
        CorporateKybDto dto = corporateKybService.verifyBusiness(request);
        return ResponseEntity.ok(ApiResponse.success("Corporate KYB verified successfully", dto));
    }

    @PostMapping("/onboard")
    public ResponseEntity<ApiResponse<CorporateKybDto>> onboardBusiness(
            @Valid @RequestBody CorporateKybRequest request) {
        CorporateKybDto dto = corporateKybService.onboardBusiness(request);
        return ResponseEntity.ok(ApiResponse.success("Corporate entity onboarded successfully", dto));
    }

    @GetMapping("/{businessId}")
    public ResponseEntity<ApiResponse<CorporateKybDto>> getBusinessKyb(
            @PathVariable String businessId) {
        CorporateKybDto dto = corporateKybService.getBusinessKyb(businessId);
        return ResponseEntity.ok(ApiResponse.success("Corporate KYB profile retrieved", dto));
    }

    @GetMapping("/{businessId}/ownership-tree")
    public ResponseEntity<ApiResponse<CorporateTreeSummaryDto>> getOwnershipTree(
            @PathVariable String businessId) {
        CorporateTreeSummaryDto dto = corporateKybService.traverseCorporateTree(businessId);
        return ResponseEntity.ok(ApiResponse.success("Corporate ownership tree and UBOs resolved", dto));
    }

    @PostMapping("/{businessId}/officers")
    public ResponseEntity<ApiResponse<CorporateOfficerDto>> addOfficer(
            @PathVariable String businessId,
            @Valid @RequestBody CorporateOfficerDto request) {
        CorporateOfficerDto dto = corporateKybService.addOfficer(request);
        return ResponseEntity.ok(ApiResponse.success("Corporate officer added successfully", dto));
    }

    @GetMapping("/{businessId}/officers")
    public ResponseEntity<ApiResponse<List<CorporateOfficerDto>>> getOfficers(
            @PathVariable String businessId) {
        List<CorporateOfficerDto> list = corporateKybService.getOfficers(businessId);
        return ResponseEntity.ok(ApiResponse.success("Corporate officers retrieved", list));
    }

    @PostMapping("/{businessId}/shareholders")
    public ResponseEntity<ApiResponse<CorporateShareholderDto>> addShareholder(
            @PathVariable String businessId,
            @Valid @RequestBody CorporateShareholderDto request) {
        CorporateShareholderDto dto = corporateKybService.addShareholder(request);
        return ResponseEntity.ok(ApiResponse.success("Corporate shareholder added successfully", dto));
    }

    @GetMapping("/{businessId}/shareholders")
    public ResponseEntity<ApiResponse<List<CorporateShareholderDto>>> getShareholders(
            @PathVariable String businessId) {
        List<CorporateShareholderDto> list = corporateKybService.getShareholders(businessId);
        return ResponseEntity.ok(ApiResponse.success("Corporate shareholders retrieved", list));
    }

    @PostMapping("/{businessId}/documents")
    public ResponseEntity<ApiResponse<CorporateDocumentDto>> addDocument(
            @PathVariable String businessId,
            @Valid @RequestBody CorporateDocumentDto request) {
        CorporateDocumentDto dto = corporateKybService.addDocument(request);
        return ResponseEntity.ok(ApiResponse.success("Corporate document added successfully", dto));
    }

    @GetMapping("/{businessId}/documents")
    public ResponseEntity<ApiResponse<List<CorporateDocumentDto>>> getDocuments(
            @PathVariable String businessId) {
        List<CorporateDocumentDto> list = corporateKybService.getDocuments(businessId);
        return ResponseEntity.ok(ApiResponse.success("Corporate documents retrieved", list));
    }

    @PostMapping("/{businessId}/evaluate-decision")
    public ResponseEntity<ApiResponse<CorporateKybDto>> evaluateDecision(
            @PathVariable String businessId) {
        CorporateKybDto dto = corporateKybService.evaluateBusinessDecision(businessId);
        return ResponseEntity.ok(ApiResponse.success("Corporate KYB decision evaluated successfully", dto));
    }
}
