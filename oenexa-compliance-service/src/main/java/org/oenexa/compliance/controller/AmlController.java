package org.oenexa.compliance.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.compliance.dto.AmlAlertDto;
import org.oenexa.compliance.dto.AmlEvaluationRequest;
import org.oenexa.compliance.service.AmlMonitoringService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/compliance/aml")
@RequiredArgsConstructor
public class AmlController {

    private final AmlMonitoringService amlMonitoringService;

    @PostMapping("/evaluate")
    public ResponseEntity<ApiResponse<AmlAlertDto>> evaluateTransaction(
            @Valid @RequestBody AmlEvaluationRequest request) {
        AmlAlertDto dto = amlMonitoringService.evaluateTransaction(request);
        return ResponseEntity.ok(ApiResponse.success("AML evaluation executed successfully", dto));
    }

    @PostMapping("/alerts/{alertId}/sar")
    public ResponseEntity<ApiResponse<AmlAlertDto>> fileSar(
            @PathVariable String alertId,
            @RequestParam(defaultValue = "Suspicious activity filed by automated compliance engine") String officerNotes) {
        AmlAlertDto dto = amlMonitoringService.fileSarReport(alertId, officerNotes);
        return ResponseEntity.ok(ApiResponse.success("SAR filed successfully", dto));
    }

    @GetMapping("/alerts/customer/{customerId}")
    public ResponseEntity<ApiResponse<List<AmlAlertDto>>> getAlertsByCustomer(
            @PathVariable String customerId) {
        List<AmlAlertDto> alerts = amlMonitoringService.getAlertsByCustomer(customerId);
        return ResponseEntity.ok(ApiResponse.success("Customer AML alerts retrieved", alerts));
    }
}
