package org.oenexa.compliance.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.compliance.dto.AmlAlertDto;
import org.oenexa.compliance.dto.AmlDispositionRequest;
import org.oenexa.compliance.dto.AmlEvaluationRequest;
import org.oenexa.compliance.dto.AmlRuleDto;
import org.oenexa.compliance.dto.AmlTransactionIngestRequest;
import org.oenexa.compliance.dto.SarFilingRequest;
import org.oenexa.compliance.dto.SuspiciousActivityReportDto;
import org.oenexa.compliance.service.AmlMonitoringService;
import org.springframework.http.MediaType;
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

    @PostMapping("/ingest-transaction")
    public ResponseEntity<ApiResponse<AmlAlertDto>> ingestTransaction(
            @Valid @RequestBody AmlTransactionIngestRequest request) {
        AmlAlertDto dto = amlMonitoringService.ingestTransaction(request);
        return ResponseEntity.ok(ApiResponse.success("Transaction ingested and evaluated successfully", dto));
    }

    @GetMapping("/alerts")
    public ResponseEntity<ApiResponse<List<AmlAlertDto>>> getAlerts(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) String customerId) {
        List<AmlAlertDto> alerts = amlMonitoringService.getAlerts(status, severity, customerId);
        return ResponseEntity.ok(ApiResponse.success("AML alerts retrieved successfully", alerts));
    }

    @GetMapping("/alerts/{alertId}")
    public ResponseEntity<ApiResponse<AmlAlertDto>> getAlertById(
            @PathVariable String alertId) {
        AmlAlertDto dto = amlMonitoringService.getAlertById(alertId);
        return ResponseEntity.ok(ApiResponse.success("AML alert details retrieved", dto));
    }

    @PostMapping("/alerts/{alertId}/disposition")
    public ResponseEntity<ApiResponse<AmlAlertDto>> updateDisposition(
            @PathVariable String alertId,
            @Valid @RequestBody AmlDispositionRequest request) {
        AmlAlertDto dto = amlMonitoringService.updateDisposition(alertId, request);
        return ResponseEntity.ok(ApiResponse.success("AML alert disposition updated successfully", dto));
    }

    @PostMapping("/alerts/{alertId}/sar")
    public ResponseEntity<ApiResponse<AmlAlertDto>> fileSar(
            @PathVariable String alertId,
            @RequestParam(defaultValue = "Suspicious activity filed by automated compliance engine") String officerNotes) {
        AmlAlertDto dto = amlMonitoringService.fileSarReport(alertId, officerNotes);
        return ResponseEntity.ok(ApiResponse.success("SAR filed successfully", dto));
    }

    @PostMapping("/sars/file")
    public ResponseEntity<ApiResponse<SuspiciousActivityReportDto>> fileOfficialSar(
            @Valid @RequestBody SarFilingRequest request) {
        SuspiciousActivityReportDto dto = amlMonitoringService.fileOfficialSar(request);
        return ResponseEntity.ok(ApiResponse.success("Official FinCEN/FIU SAR filed successfully", dto));
    }

    @GetMapping("/sars")
    public ResponseEntity<ApiResponse<List<SuspiciousActivityReportDto>>> getAllSars() {
        List<SuspiciousActivityReportDto> list = amlMonitoringService.getAllSars();
        return ResponseEntity.ok(ApiResponse.success("Filed SAR reports retrieved successfully", list));
    }

    @GetMapping("/sars/{sarId}")
    public ResponseEntity<ApiResponse<SuspiciousActivityReportDto>> getSarById(
            @PathVariable String sarId) {
        SuspiciousActivityReportDto dto = amlMonitoringService.getSarById(sarId);
        return ResponseEntity.ok(ApiResponse.success("SAR details retrieved", dto));
    }

    @GetMapping(value = "/sars/{sarId}/export", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> exportSarXml(
            @PathVariable String sarId) {
        String xml = amlMonitoringService.exportSarXml(sarId);
        return ResponseEntity.ok(xml);
    }

    @GetMapping("/rules")
    public ResponseEntity<ApiResponse<List<AmlRuleDto>>> getActiveRules() {
        List<AmlRuleDto> rules = amlMonitoringService.getActiveRules();
        return ResponseEntity.ok(ApiResponse.success("Active AML monitoring rules retrieved", rules));
    }

    @GetMapping("/alerts/customer/{customerId}")
    public ResponseEntity<ApiResponse<List<AmlAlertDto>>> getAlertsByCustomer(
            @PathVariable String customerId) {
        List<AmlAlertDto> alerts = amlMonitoringService.getAlertsByCustomer(customerId);
        return ResponseEntity.ok(ApiResponse.success("Customer AML alerts retrieved", alerts));
    }
}
