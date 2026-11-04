package org.oenexa.compliance.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.compliance.dto.CorporateKybDto;
import org.oenexa.compliance.dto.CorporateKybRequest;
import org.oenexa.compliance.service.CorporateKybService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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

    @GetMapping("/{businessId}")
    public ResponseEntity<ApiResponse<CorporateKybDto>> getBusinessKyb(
            @PathVariable String businessId) {
        CorporateKybDto dto = corporateKybService.getBusinessKyb(businessId);
        return ResponseEntity.ok(ApiResponse.success("Corporate KYB profile retrieved", dto));
    }
}
