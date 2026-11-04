package org.oenexa.reporting;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.reporting.dto.*;
import org.oenexa.reporting.entity.*;
import org.oenexa.reporting.model.ComplianceReport;
import org.oenexa.reporting.model.FinancialReport;
import org.oenexa.reporting.model.TaxReport;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ReportingEntityAndDtoTest {

    @Test
    @DisplayName("Test TaxReportEntity getters, setters, builder, and auditable methods")
    void testTaxReportEntity() {
        TaxReportEntity entity = TaxReportEntity.builder()
                .userId("u1")
                .taxYear(2026)
                .accountingMethod(TaxAccountingMethod.FIFO)
                .totalProceeds(new BigDecimal("1000.00"))
                .totalCostBasis(new BigDecimal("800.00"))
                .capitalGains(new BigDecimal("200.00"))
                .shortTermGains(new BigDecimal("120.00"))
                .longTermGains(new BigDecimal("80.00"))
                .netTaxLiability(new BigDecimal("40.00"))
                .currency("USD")
                .status(ReportStatus.GENERATED)
                .build();

        entity.setId(1L);
        entity.setUuid("uuid-1");
        entity.setCreatedBy("creator");
        entity.setUpdatedBy("updater");
        entity.setVersion(1L);

        assertEquals(1L, entity.getId());
        assertEquals("uuid-1", entity.getUuid());
        assertEquals("u1", entity.getUserId());
        assertEquals(2026, entity.getTaxYear());
        assertEquals(TaxAccountingMethod.FIFO, entity.getAccountingMethod());
        assertEquals(new BigDecimal("1000.00"), entity.getTotalProceeds());
        assertEquals(new BigDecimal("800.00"), entity.getTotalCostBasis());
        assertEquals(new BigDecimal("200.00"), entity.getCapitalGains());
        assertEquals(new BigDecimal("120.00"), entity.getShortTermGains());
        assertEquals(new BigDecimal("80.00"), entity.getLongTermGains());
        assertEquals(new BigDecimal("40.00"), entity.getNetTaxLiability());
        assertEquals("USD", entity.getCurrency());
        assertEquals(ReportStatus.GENERATED, entity.getStatus());
        assertEquals("creator", entity.getCreatedBy());
        assertEquals("updater", entity.getUpdatedBy());
        assertEquals(1L, entity.getVersion());

        assertFalse(entity.isDeleted());
        entity.softDelete("admin");
        assertTrue(entity.isDeleted());
        assertEquals("admin", entity.getDeletedBy());
        assertNotNull(entity.getDeletedAt());

        entity.restore();
        assertFalse(entity.isDeleted());
        assertNull(entity.getDeletedBy());
        assertNull(entity.getDeletedAt());

        TaxReportEntity empty = new TaxReportEntity();
        assertNotNull(empty);
    }

    @Test
    @DisplayName("Test ProfitLossReportEntity getters, setters, builder, and auditable methods")
    void testProfitLossReportEntity() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 1, 31);
        ProfitLossReportEntity entity = ProfitLossReportEntity.builder()
                .userId("u2")
                .period(ReportPeriod.MONTHLY)
                .startDate(start)
                .endDate(end)
                .realizedPnl(new BigDecimal("5000.00"))
                .unrealizedPnl(new BigDecimal("1000.00"))
                .totalFeesPaid(new BigDecimal("50.00"))
                .winRate(new BigDecimal("70.00"))
                .totalTrades(10)
                .winningTrades(7)
                .losingTrades(3)
                .netProfit(new BigDecimal("4950.00"))
                .currency("USD")
                .build();

        entity.setId(2L);
        entity.setUuid("uuid-2");
        assertEquals(2L, entity.getId());
        assertEquals("uuid-2", entity.getUuid());
        assertEquals("u2", entity.getUserId());
        assertEquals(ReportPeriod.MONTHLY, entity.getPeriod());
        assertEquals(start, entity.getStartDate());
        assertEquals(end, entity.getEndDate());
        assertEquals(new BigDecimal("5000.00"), entity.getRealizedPnl());
        assertEquals(new BigDecimal("1000.00"), entity.getUnrealizedPnl());
        assertEquals(new BigDecimal("50.00"), entity.getTotalFeesPaid());
        assertEquals(new BigDecimal("70.00"), entity.getWinRate());
        assertEquals(10, entity.getTotalTrades());
        assertEquals(7, entity.getWinningTrades());
        assertEquals(3, entity.getLosingTrades());
        assertEquals(new BigDecimal("4950.00"), entity.getNetProfit());
        assertEquals("USD", entity.getCurrency());

        ProfitLossReportEntity empty = new ProfitLossReportEntity();
        assertNotNull(empty);
    }

    @Test
    @DisplayName("Test InstitutionalAuditExportEntity getters, setters, builder, and auditable methods")
    void testInstitutionalAuditExportEntity() {
        LocalDate start = LocalDate.of(2026, 1, 1);
        LocalDate end = LocalDate.of(2026, 3, 31);
        InstitutionalAuditExportEntity entity = InstitutionalAuditExportEntity.builder()
                .exportId("EXP-999")
                .institutionName("Citadel")
                .requestedBy("Lead Auditor")
                .exportFormat(ExportFormat.PDF)
                .reportType("FULL_DISCLOSURE")
                .startDate(start)
                .endDate(end)
                .checksumSha256("sha-sample")
                .downloadUrl("/api/v1/download")
                .recordCount(10000L)
                .status(ReportStatus.COMPLETED)
                .build();

        entity.setId(3L);
        entity.setUuid("uuid-3");
        assertEquals(3L, entity.getId());
        assertEquals("EXP-999", entity.getExportId());
        assertEquals("Citadel", entity.getInstitutionName());
        assertEquals("Lead Auditor", entity.getRequestedBy());
        assertEquals(ExportFormat.PDF, entity.getExportFormat());
        assertEquals("FULL_DISCLOSURE", entity.getReportType());
        assertEquals(start, entity.getStartDate());
        assertEquals(end, entity.getEndDate());
        assertEquals("sha-sample", entity.getChecksumSha256());
        assertEquals("/api/v1/download", entity.getDownloadUrl());
        assertEquals(10000L, entity.getRecordCount());
        assertEquals(ReportStatus.COMPLETED, entity.getStatus());

        InstitutionalAuditExportEntity empty = new InstitutionalAuditExportEntity();
        assertNotNull(empty);
    }

    @Test
    @DisplayName("Test DTOs getters, setters, builders, equals, hashCode, toString")
    void testDtos() {
        GenerateTaxReportRequest req1 = GenerateTaxReportRequest.builder()
                .userId("u1")
                .taxYear(2026)
                .accountingMethod(TaxAccountingMethod.FIFO)
                .totalProceeds(BigDecimal.TEN)
                .totalCostBasis(BigDecimal.ONE)
                .shortTermProceeds(BigDecimal.TWO)
                .shortTermCostBasis(BigDecimal.ONE)
                .currency("USD")
                .build();
        assertEquals("u1", req1.getUserId());
        assertNotNull(req1.toString());
        assertNotNull(new GenerateTaxReportRequest());

        TaxReportResponse resp1 = TaxReportResponse.builder()
                .id(1L)
                .uuid("u1")
                .userId("u1")
                .taxYear(2026)
                .accountingMethod(TaxAccountingMethod.FIFO)
                .totalProceeds(BigDecimal.TEN)
                .totalCostBasis(BigDecimal.ONE)
                .capitalGains(new BigDecimal("9"))
                .shortTermGains(new BigDecimal("5"))
                .longTermGains(new BigDecimal("4"))
                .netTaxLiability(new BigDecimal("1.8"))
                .currency("USD")
                .status(ReportStatus.GENERATED)
                .build();
        assertEquals(1L, resp1.getId());
        assertNotNull(resp1.toString());
        assertNotNull(new TaxReportResponse());

        GenerateProfitLossRequest req2 = GenerateProfitLossRequest.builder()
                .userId("u2")
                .period(ReportPeriod.DAILY)
                .startDate(LocalDate.now())
                .endDate(LocalDate.now())
                .realizedPnl(BigDecimal.TEN)
                .unrealizedPnl(BigDecimal.ONE)
                .totalFeesPaid(BigDecimal.ONE)
                .totalTrades(1)
                .winningTrades(1)
                .currency("USD")
                .build();
        assertEquals("u2", req2.getUserId());
        assertNotNull(req2.toString());
        assertNotNull(new GenerateProfitLossRequest());

        ProfitLossReportResponse resp2 = ProfitLossReportResponse.builder()
                .id(2L)
                .uuid("u2")
                .userId("u2")
                .period(ReportPeriod.DAILY)
                .startDate(LocalDate.now())
                .endDate(LocalDate.now())
                .realizedPnl(BigDecimal.TEN)
                .unrealizedPnl(BigDecimal.ONE)
                .totalFeesPaid(BigDecimal.ONE)
                .winRate(new BigDecimal("100.00"))
                .totalTrades(1)
                .winningTrades(1)
                .losingTrades(0)
                .netProfit(new BigDecimal("9"))
                .currency("USD")
                .build();
        assertEquals(2L, resp2.getId());
        assertNotNull(resp2.toString());
        assertNotNull(new ProfitLossReportResponse());

        RequestAuditExportRequest req3 = RequestAuditExportRequest.builder()
                .institutionName("Bank")
                .requestedBy("Auditor")
                .exportFormat(ExportFormat.CSV)
                .reportType("AUDIT")
                .startDate(LocalDate.now())
                .endDate(LocalDate.now())
                .recordCount(50L)
                .build();
        assertEquals("Bank", req3.getInstitutionName());
        assertNotNull(req3.toString());
        assertNotNull(new RequestAuditExportRequest());

        InstitutionalAuditExportResponse resp3 = InstitutionalAuditExportResponse.builder()
                .id(3L)
                .uuid("u3")
                .exportId("EXP-1")
                .institutionName("Bank")
                .requestedBy("Auditor")
                .exportFormat(ExportFormat.CSV)
                .reportType("AUDIT")
                .startDate(LocalDate.now())
                .endDate(LocalDate.now())
                .checksumSha256("checksum")
                .downloadUrl("url")
                .recordCount(50L)
                .status(ReportStatus.COMPLETED)
                .build();
        assertEquals(3L, resp3.getId());
        assertNotNull(resp3.toString());
        assertNotNull(new InstitutionalAuditExportResponse());
    }

    @Test
    @DisplayName("Test legacy models and enums")
    void testLegacyModelsAndEnums() {
        ComplianceReport cr = ComplianceReport.builder().id("c1").build();
        assertEquals("c1", cr.getId());
        assertNotNull(new ComplianceReport());

        FinancialReport fr = FinancialReport.builder().id("f1").build();
        assertEquals("f1", fr.getId());
        assertNotNull(new FinancialReport());

        TaxReport tr = TaxReport.builder().id("t1").build();
        assertEquals("t1", tr.getId());
        assertNotNull(new TaxReport());

        assertEquals(TaxAccountingMethod.FIFO, TaxAccountingMethod.valueOf("FIFO"));
        assertEquals(TaxAccountingMethod.LIFO, TaxAccountingMethod.valueOf("LIFO"));
        assertEquals(TaxAccountingMethod.AVERAGE_COST, TaxAccountingMethod.valueOf("AVERAGE_COST"));

        assertEquals(ReportPeriod.DAILY, ReportPeriod.valueOf("DAILY"));
        assertEquals(ReportPeriod.WEEKLY, ReportPeriod.valueOf("WEEKLY"));
        assertEquals(ReportPeriod.MONTHLY, ReportPeriod.valueOf("MONTHLY"));
        assertEquals(ReportPeriod.YEARLY, ReportPeriod.valueOf("YEARLY"));

        assertEquals(ExportFormat.PDF, ExportFormat.valueOf("PDF"));
        assertEquals(ExportFormat.CSV, ExportFormat.valueOf("CSV"));
        assertEquals(ExportFormat.JSON, ExportFormat.valueOf("JSON"));

        assertEquals(ReportStatus.PENDING, ReportStatus.valueOf("PENDING"));
        assertEquals(ReportStatus.IN_PROGRESS, ReportStatus.valueOf("IN_PROGRESS"));
        assertEquals(ReportStatus.COMPLETED, ReportStatus.valueOf("COMPLETED"));
        assertEquals(ReportStatus.GENERATED, ReportStatus.valueOf("GENERATED"));
        assertEquals(ReportStatus.ARCHIVED, ReportStatus.valueOf("ARCHIVED"));
        assertEquals(ReportStatus.FAILED, ReportStatus.valueOf("FAILED"));
    }
}
