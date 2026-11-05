package org.oenexa.compliance.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.compliance.dto.AccountTakeoverEvaluationRequest;
import org.oenexa.compliance.dto.AccountTakeoverEvaluationResponse;
import org.oenexa.compliance.dto.FraudScreeningRequest;
import org.oenexa.compliance.dto.FraudScreeningResponse;
import org.oenexa.compliance.dto.TransactionFraudEvaluationRequest;
import org.oenexa.compliance.dto.TransactionFraudEvaluationResponse;
import org.oenexa.compliance.service.FraudDetectionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/compliance/fraud")
@RequiredArgsConstructor
public class FraudController {

    private final FraudDetectionService fraudDetectionService;

    @PostMapping("/screen")
    public ResponseEntity<ApiResponse<FraudScreeningResponse>> screenForFraud(
            @Valid @RequestBody FraudScreeningRequest request) {
        FraudScreeningResponse response = fraudDetectionService.screenForFraud(request);
        return ResponseEntity.ok(ApiResponse.success("Fraud screening completed", response));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<ApiResponse<List<FraudScreeningResponse>>> getAssessments(
            @PathVariable String customerId) {
        List<FraudScreeningResponse> responses = fraudDetectionService.getAssessmentsByCustomer(customerId);
        return ResponseEntity.ok(ApiResponse.success("Customer fraud assessments retrieved", responses));
    }

    @PostMapping("/evaluate-transaction")
    public ResponseEntity<ApiResponse<TransactionFraudEvaluationResponse>> evaluateTransactionFraud(
            @Valid @RequestBody TransactionFraudEvaluationRequest request) {
        TransactionFraudEvaluationResponse response = fraudDetectionService.evaluateTransactionFraud(request);
        return ResponseEntity.ok(ApiResponse.success("Transaction fraud evaluation completed", response));
    }

    @PostMapping("/evaluate-ato")
    public ResponseEntity<ApiResponse<AccountTakeoverEvaluationResponse>> evaluateAccountTakeover(
            @Valid @RequestBody AccountTakeoverEvaluationRequest request) {
        AccountTakeoverEvaluationResponse response = fraudDetectionService.evaluateAccountTakeover(request);
        return ResponseEntity.ok(ApiResponse.success("Account takeover evaluation completed", response));
    }

    @GetMapping("/{assessmentId}")
    public ResponseEntity<ApiResponse<TransactionFraudEvaluationResponse>> getAssessmentById(
            @PathVariable String assessmentId) {
        TransactionFraudEvaluationResponse response = fraudDetectionService.getAssessmentById(assessmentId);
        return ResponseEntity.ok(ApiResponse.success("Fraud assessment retrieved", response));
    }
}
