package org.oenexa.compliance.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.common.dto.ComplianceEvaluationResult;
import org.oenexa.compliance.dto.GatekeeperEvaluationDto;
import org.oenexa.compliance.dto.GoldenRuleEvaluationRequest;
import org.oenexa.compliance.service.ComplianceGatekeeperService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/compliance/gatekeeper")
@RequiredArgsConstructor
public class ComplianceGatekeeperController {

    private final ComplianceGatekeeperService complianceGatekeeperService;

    @PostMapping("/evaluate")
    public ResponseEntity<ApiResponse<ComplianceEvaluationResult>> evaluateAccess(
            @Valid @RequestBody GoldenRuleEvaluationRequest request) {
        ComplianceEvaluationResult result = complianceGatekeeperService.evaluateAccess(request);
        return ResponseEntity.ok(ApiResponse.success("Access permitted by OENEXA Golden Rule", result));
    }

    @PostMapping("/assess")
    public ResponseEntity<ApiResponse<ComplianceEvaluationResult>> assessAccess(
            @Valid @RequestBody GoldenRuleEvaluationRequest request) {
        ComplianceEvaluationResult result = complianceGatekeeperService.assessAccess(request);
        String msg = result.approved() ? "Access assessment: APPROVED" : "Access assessment: REJECTED";
        return ResponseEntity.ok(ApiResponse.success(msg, result));
    }

    @GetMapping("/history/{customerId}")
    public ResponseEntity<ApiResponse<List<GatekeeperEvaluationDto>>> getHistory(
            @PathVariable String customerId) {
        List<GatekeeperEvaluationDto> history = complianceGatekeeperService.getEvaluationsByCustomer(customerId);
        return ResponseEntity.ok(ApiResponse.success("Gatekeeper evaluation history retrieved successfully", history));
    }
}
