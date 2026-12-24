package org.oenexa.reporting.service.impl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.reporting.dto.GenerateProfitLossRequest;
import org.oenexa.reporting.dto.GenerateTaxReportRequest;
import org.oenexa.reporting.dto.RequestAuditExportRequest;
import org.oenexa.reporting.entity.*;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ReportServiceImpl: Null-Fallback Edge Branches for 100% JaCoCo")
class ReportServiceEdgeCoverageTest {

    @Test
    @DisplayName("Given null optional fields on tax, P&L, and audit export requests, when generated, then defaults apply cleanly")
    void givenNullOptionalFields_whenGeneratingReports_thenDefaultsApply() {
        ReportServiceImpl service = new ReportServiceImpl();

        // 1. Tax report with null accountingMethod -> defaults to FIFO
        var tax = service.generateTaxReport(GenerateTaxReportRequest.builder()
                .userId("u-edge")
                .taxYear(2026)
                .accountingMethod(null)
                .totalProceeds(new BigDecimal("10000"))
                .totalCostBasis(new BigDecimal("8000"))
                .build());
        assertEquals(TaxAccountingMethod.FIFO, tax.getAccountingMethod());

        // 2. P&L report with null period, startDate, endDate, unrealizedPnl
        var pnl = service.generateProfitLossReport(GenerateProfitLossRequest.builder()
                .userId("u-edge")
                .period(null)
                .startDate(null)
                .endDate(null)
                .realizedPnl(new BigDecimal("500"))
                .unrealizedPnl(null)
                .totalFeesPaid(new BigDecimal("10"))
                .totalTrades(5)
                .winningTrades(3)
                .build());
        assertNotNull(pnl.getStartDate());
        assertNotNull(pnl.getEndDate());
        assertEquals(BigDecimal.ZERO, pnl.getUnrealizedPnl());

        // 3. Audit export with null recordCount -> defaults to 0L
        var export = service.requestAuditExport(RequestAuditExportRequest.builder()
                .institutionName("OENEXA Prime")
                .requestedBy("auditor-1")
                .reportType("TAX_SUMMARY")
                .exportFormat(ExportFormat.values()[0])
                .recordCount(null)
                .build());
        assertEquals(0L, export.getRecordCount());
    }
}
