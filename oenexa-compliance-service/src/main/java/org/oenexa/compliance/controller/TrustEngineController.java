package org.oenexa.compliance.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.compliance.dto.TrustScoreRequest;
import org.oenexa.compliance.dto.TrustScoreResponse;
import org.oenexa.compliance.service.TrustEngineService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/compliance/trust")
@RequiredArgsConstructor
public class TrustEngineController {

    private final TrustEngineService trustEngineService;

    @PostMapping("/evaluate")
    public ResponseEntity<ApiResponse<TrustScoreResponse>> evaluateTrust(
            @Valid @RequestBody TrustScoreRequest request) {
        TrustScoreResponse response = trustEngineService.evaluateAndRecordTrust(request);
        return ResponseEntity.ok(ApiResponse.success("Trust score evaluated successfully", response));
    }

    @PostMapping("/evaluate-dynamic/{customerId}")
    public ResponseEntity<ApiResponse<TrustScoreResponse>> evaluateTrustDynamically(
            @PathVariable String customerId) {
        TrustScoreResponse response = trustEngineService.evaluateTrustDynamically(customerId);
        return ResponseEntity.ok(ApiResponse.success("Dynamic trust score evaluated successfully", response));
    }

    @GetMapping("/{customerId}")
    public ResponseEntity<ApiResponse<TrustScoreResponse>> getTrustProfile(
            @PathVariable String customerId) {
        TrustScoreResponse response = trustEngineService.getTrustProfile(customerId);
        return ResponseEntity.ok(ApiResponse.success("Trust profile retrieved successfully", response));
    }
}
