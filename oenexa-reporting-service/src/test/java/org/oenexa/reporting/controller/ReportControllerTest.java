package org.oenexa.reporting.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.reporting.dto.*;
import org.oenexa.reporting.entity.ExportFormat;
import org.oenexa.reporting.entity.ReportPeriod;
import org.oenexa.reporting.entity.TaxAccountingMethod;
import org.oenexa.reporting.repository.fake.InMemoryInstitutionalAuditExportRepository;
import org.oenexa.reporting.repository.fake.InMemoryProfitLossReportRepository;
import org.oenexa.reporting.repository.fake.InMemoryTaxReportRepository;
import org.oenexa.reporting.service.impl.ReportServiceImpl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReportControllerTest {

    private ReportServiceImpl reportService;
    private ReportController controller;

    @BeforeEach
    void setUp() {
        InMemoryTaxReportRepository taxRepo = new InMemoryTaxReportRepository();
        InMemoryProfitLossReportRepository pnlRepo = new InMemoryProfitLossReportRepository();
        InMemoryInstitutionalAuditExportRepository auditRepo = new InMemoryInstitutionalAuditExportRepository();

        reportService = new ReportServiceImpl(taxRepo, pnlRepo, auditRepo);
        controller = new ReportController(reportService);
    }

    @Test
    @DisplayName("Given default constructor, When endpoints called, Then return responses safely")
    void testDefaultConstructor() {
        ReportController defaultController = new ReportController();
        assertNotNull(defaultController);

        ResponseEntity<ApiResponse<TaxReportResponse>> r1 = defaultController.generateTaxReport(new GenerateTaxReportRequest());
        assertEquals(HttpStatus.CREATED, r1.getStatusCode());
        assertNull(r1.getBody().getData());

        ResponseEntity<ApiResponse<List<TaxReportResponse>>> r2 = defaultController.getTaxReportsByUser("U1");
        assertEquals(HttpStatus.OK, r2.getStatusCode());
        assertTrue(r2.getBody().getData().isEmpty());

        ResponseEntity<ApiResponse<ProfitLossReportResponse>> r3 = defaultController.generateProfitLoss(new GenerateProfitLossRequest());
        assertEquals(HttpStatus.CREATED, r3.getStatusCode());
        assertNull(r3.getBody().getData());

        ResponseEntity<ApiResponse<List<ProfitLossReportResponse>>> r4 = defaultController.getProfitLossReportsByUser("U1");
        assertEquals(HttpStatus.OK, r4.getStatusCode());
        assertTrue(r4.getBody().getData().isEmpty());

        ResponseEntity<ApiResponse<InstitutionalAuditExportResponse>> r5 = defaultController.requestAuditExport(new RequestAuditExportRequest());
        assertEquals(HttpStatus.CREATED, r5.getStatusCode());
        assertNull(r5.getBody().getData());

        ResponseEntity<ApiResponse<InstitutionalAuditExportResponse>> r6 = defaultController.getAuditExport("EXP-1");
        assertEquals(HttpStatus.OK, r6.getStatusCode());
        assertNull(r6.getBody().getData());
    }

    @Test
    @DisplayName("Given valid tax request, When generateTaxReport is called, Then return 201 CREATED")
    void testGenerateTaxReport() {
        GenerateTaxReportRequest request = GenerateTaxReportRequest.builder()
                .userId("trader-101")
                .taxYear(2026)
                .accountingMethod(TaxAccountingMethod.FIFO)
                .totalProceeds(new BigDecimal("100000.00"))
                .totalCostBasis(new BigDecimal("70000.00"))
                .currency("USD")
                .build();

        ResponseEntity<ApiResponse<TaxReportResponse>> response = controller.generateTaxReport(request);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertTrue(response.getBody().isSuccess());
        assertNotNull(response.getBody().getData());
        assertEquals(new BigDecimal("30000.00"), response.getBody().getData().getCapitalGains());

        ResponseEntity<ApiResponse<List<TaxReportResponse>>> listResp = controller.getTaxReportsByUser("trader-101");
        assertEquals(HttpStatus.OK, listResp.getStatusCode());
        assertEquals(1, listResp.getBody().getData().size());
    }

    @Test
    @DisplayName("Given valid P&L request, When generateProfitLoss is called, Then return 201 CREATED")
    void testGenerateProfitLoss() {
        GenerateProfitLossRequest request = GenerateProfitLossRequest.builder()
                .userId("trader-101")
                .period(ReportPeriod.MONTHLY)
                .startDate(LocalDate.now().minusDays(30))
                .endDate(LocalDate.now())
                .realizedPnl(new BigDecimal("8000.00"))
                .unrealizedPnl(new BigDecimal("1500.00"))
                .totalFeesPaid(new BigDecimal("120.00"))
                .totalTrades(20)
                .winningTrades(15)
                .currency("USD")
                .build();

        ResponseEntity<ApiResponse<ProfitLossReportResponse>> response = controller.generateProfitLoss(request);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertTrue(response.getBody().isSuccess());
        assertNotNull(response.getBody().getData());
        assertEquals(new BigDecimal("75.00"), response.getBody().getData().getWinRate());

        ResponseEntity<ApiResponse<List<ProfitLossReportResponse>>> listResp = controller.getProfitLossReportsByUser("trader-101");
        assertEquals(HttpStatus.OK, listResp.getStatusCode());
        assertEquals(1, listResp.getBody().getData().size());
    }

    @Test
    @DisplayName("Given valid audit export request, When requestAuditExport is called, Then return 201 CREATED")
    void testRequestAuditExport() {
        RequestAuditExportRequest request = RequestAuditExportRequest.builder()
                .institutionName("Bank of America")
                .requestedBy("Audit VP")
                .exportFormat(ExportFormat.JSON)
                .reportType("ANNUAL_SETTLEMENT_REPORT")
                .startDate(LocalDate.of(2025, 1, 1))
                .endDate(LocalDate.of(2025, 12, 31))
                .recordCount(500000L)
                .build();

        ResponseEntity<ApiResponse<InstitutionalAuditExportResponse>> response = controller.requestAuditExport(request);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertTrue(response.getBody().isSuccess());
        assertNotNull(response.getBody().getData());

        String exportId = response.getBody().getData().getExportId();
        ResponseEntity<ApiResponse<InstitutionalAuditExportResponse>> getResp = controller.getAuditExport(exportId);
        assertEquals(HttpStatus.OK, getResp.getStatusCode());
        assertEquals(exportId, getResp.getBody().getData().getExportId());
    }
}
