package org.oenexa.reporting.controller;

import jakarta.validation.Valid;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.reporting.dto.*;
import org.oenexa.reporting.service.ReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController() {
        this.reportService = null;
    }

    @Autowired
    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping("/tax/generate")
    public ResponseEntity<ApiResponse<TaxReportResponse>> generateTaxReport(@Valid @RequestBody GenerateTaxReportRequest request) {
        TaxReportResponse response = reportService != null ? reportService.generateTaxReport(request) : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Tax report generated successfully", response));
    }

    @GetMapping("/tax/user/{userId}")
    public ResponseEntity<ApiResponse<List<TaxReportResponse>>> getTaxReportsByUser(@PathVariable("userId") String userId) {
        List<TaxReportResponse> response = reportService != null ? reportService.getTaxReportsByUser(userId) : List.of();
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/pnl/generate")
    public ResponseEntity<ApiResponse<ProfitLossReportResponse>> generateProfitLoss(@Valid @RequestBody GenerateProfitLossRequest request) {
        ProfitLossReportResponse response = reportService != null ? reportService.generateProfitLossReport(request) : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("P&L report generated successfully", response));
    }

    @GetMapping("/pnl/user/{userId}")
    public ResponseEntity<ApiResponse<List<ProfitLossReportResponse>>> getProfitLossReportsByUser(@PathVariable("userId") String userId) {
        List<ProfitLossReportResponse> response = reportService != null ? reportService.getProfitLossReportsByUser(userId) : List.of();
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/audit/export")
    public ResponseEntity<ApiResponse<InstitutionalAuditExportResponse>> requestAuditExport(@Valid @RequestBody RequestAuditExportRequest request) {
        InstitutionalAuditExportResponse response = reportService != null ? reportService.requestAuditExport(request) : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Institutional audit export initiated", response));
    }

    @GetMapping("/audit/{exportId}")
    public ResponseEntity<ApiResponse<InstitutionalAuditExportResponse>> getAuditExport(@PathVariable("exportId") String exportId) {
        InstitutionalAuditExportResponse response = reportService != null ? reportService.getAuditExport(exportId) : null;
        return ResponseEntity.ok(ApiResponse.success(response));
    }
}
