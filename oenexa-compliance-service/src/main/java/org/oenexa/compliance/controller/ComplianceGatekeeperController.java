package org.oenexa.compliance.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.common.dto.ComplianceEvaluationResult;
import org.oenexa.compliance.dto.GoldenRuleEvaluationRequest;
import org.oenexa.compliance.service.ComplianceGatekeeperService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
