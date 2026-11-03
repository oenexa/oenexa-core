package org.oenexa.reporting.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.reporting.dto.*;
import org.oenexa.reporting.entity.*;
import org.oenexa.reporting.repository.fake.InMemoryInstitutionalAuditExportRepository;
import org.oenexa.reporting.repository.fake.InMemoryProfitLossReportRepository;
import org.oenexa.reporting.repository.fake.InMemoryTaxReportRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReportServiceImplTest {

    private InMemoryTaxReportRepository taxReportRepository;
    private InMemoryProfitLossReportRepository profitLossReportRepository;
    private InMemoryInstitutionalAuditExportRepository institutionalAuditExportRepository;
    private ReportServiceImpl service;

    @BeforeEach
    void setUp() {
        taxReportRepository = new InMemoryTaxReportRepository();
        profitLossReportRepository = new InMemoryProfitLossReportRepository();
        institutionalAuditExportRepository = new InMemoryInstitutionalAuditExportRepository();
        service = new ReportServiceImpl(taxReportRepository, profitLossReportRepository, institutionalAuditExportRepository);
    }

    @Test
    @DisplayName("Given default constructor with null repositories, When methods are called, Then execute without failure")
    void testDefaultConstructor() {
        ReportServiceImpl defaultService = new ReportServiceImpl();
        assertNotNull(defaultService);

        GenerateTaxReportRequest taxReq = GenerateTaxReportRequest.builder()
                .userId("U1")
                .taxYear(2026)
                .accountingMethod(TaxAccountingMethod.FIFO)
                .totalProceeds(new BigDecimal("10000.00"))
                .totalCostBasis(new BigDecimal("8000.00"))
                .build();
        TaxReportResponse taxResp = defaultService.generateTaxReport(taxReq);
        assertNotNull(taxResp);
        assertEquals(new BigDecimal("2000.00"), taxResp.getCapitalGains());

        assertTrue(defaultService.getTaxReportsByUser("U1").isEmpty());

        GenerateProfitLossRequest pnlReq = GenerateProfitLossRequest.builder()
                .userId("U1")
                .period(ReportPeriod.MONTHLY)
                .startDate(LocalDate.now().minusDays(30))
                .endDate(LocalDate.now())
                .realizedPnl(new BigDecimal("5000.00"))
                .unrealizedPnl(new BigDecimal("1000.00"))
                .totalFeesPaid(new BigDecimal("50.00"))
                .totalTrades(10)
                .winningTrades(7)
                .build();
        ProfitLossReportResponse pnlResp = defaultService.generateProfitLossReport(pnlReq);
        assertNotNull(pnlResp);

        assertTrue(defaultService.getProfitLossReportsByUser("U1").isEmpty());

        RequestAuditExportRequest auditReq = RequestAuditExportRequest.builder()
                .institutionName("JPMorgan")
                .requestedBy("Auditor-1")
                .exportFormat(ExportFormat.PDF)
                .reportType("FULL_AUDIT")
                .startDate(LocalDate.now().minusDays(90))
                .endDate(LocalDate.now())
                .recordCount(100L)
                .build();
        InstitutionalAuditExportResponse auditResp = defaultService.requestAuditExport(auditReq);
        assertNotNull(auditResp);

        assertNull(defaultService.getAuditExport("EXP-123"));

        assertDoesNotThrow(() -> defaultService.generateFinancialReport());
        assertDoesNotThrow(() -> defaultService.generateTaxReport());
        assertDoesNotThrow(() -> defaultService.generateComplianceReport());
    }

    @Test
    @DisplayName("Given positive capital gains, When generateTaxReport is called, Then calculate 20% net tax liability")
    void testGenerateTaxReportGain() {
        GenerateTaxReportRequest request = GenerateTaxReportRequest.builder()
                .userId("user-tax-1")
                .taxYear(2026)
                .accountingMethod(TaxAccountingMethod.FIFO)
                .totalProceeds(new BigDecimal("50000.0000"))
                .totalCostBasis(new BigDecimal("30000.0000"))
                .shortTermProceeds(new BigDecimal("20000.0000"))
                .shortTermCostBasis(new BigDecimal("10000.0000"))
                .currency("USD")
                .build();

        TaxReportResponse response = service.generateTaxReport(request);
        assertNotNull(response);
        assertEquals("user-tax-1", response.getUserId());
        assertEquals(2026, response.getTaxYear());
        assertEquals(TaxAccountingMethod.FIFO, response.getAccountingMethod());
        assertEquals(new BigDecimal("20000.0000"), response.getCapitalGains());
        assertEquals(new BigDecimal("10000.0000"), response.getShortTermGains());
        assertEquals(new BigDecimal("10000.0000"), response.getLongTermGains());
        assertEquals(new BigDecimal("4000.0000"), response.getNetTaxLiability());
        assertEquals("USD", response.getCurrency());
        assertEquals(ReportStatus.GENERATED, response.getStatus());

        assertEquals(1, taxReportRepository.count());
    }

    @Test
    @DisplayName("Given capital loss, When generateTaxReport is called, Then net tax liability is zero")
    void testGenerateTaxReportLoss() {
        GenerateTaxReportRequest request = GenerateTaxReportRequest.builder()
                .userId("user-tax-2")
                .taxYear(2026)
                .accountingMethod(TaxAccountingMethod.LIFO)
                .totalProceeds(new BigDecimal("15000.0000"))
                .totalCostBasis(new BigDecimal("25000.0000"))
                .build();

        TaxReportResponse response = service.generateTaxReport(request);
        assertEquals(new BigDecimal("-10000.0000"), response.getCapitalGains());
        assertEquals(new BigDecimal("0.0000"), response.getNetTaxLiability());
    }

    @Test
    @DisplayName("Given null request or mandatory fields, When generateTaxReport is called, Then throw IllegalArgumentException")
    void testGenerateTaxReportNullChecks() {
        assertThrows(IllegalArgumentException.class, () -> service.generateTaxReport(null));
        assertThrows(IllegalArgumentException.class, () -> service.generateTaxReport(GenerateTaxReportRequest.builder().userId(null).build()));
        assertThrows(IllegalArgumentException.class, () -> service.generateTaxReport(GenerateTaxReportRequest.builder().userId("U").taxYear(null).build()));
        assertThrows(IllegalArgumentException.class, () -> service.generateTaxReport(GenerateTaxReportRequest.builder().userId("U").taxYear(2026).totalProceeds(null).build()));
        assertThrows(IllegalArgumentException.class, () -> service.generateTaxReport(GenerateTaxReportRequest.builder().userId("U").taxYear(2026).totalProceeds(BigDecimal.ONE).totalCostBasis(null).build()));
    }

    @Test
    @DisplayName("Given userId, When getTaxReportsByUser is called, Then return matching list")
    void testGetTaxReportsByUser() {
        GenerateTaxReportRequest req = GenerateTaxReportRequest.builder()
                .userId("user-user-1")
                .taxYear(2025)
                .accountingMethod(TaxAccountingMethod.AVERAGE_COST)
                .totalProceeds(new BigDecimal("20000.00"))
                .totalCostBasis(new BigDecimal("15000.00"))
                .build();
        service.generateTaxReport(req);

        List<TaxReportResponse> reports = service.getTaxReportsByUser("user-user-1");
        assertEquals(1, reports.size());
        assertEquals(2025, reports.get(0).getTaxYear());

        assertTrue(service.getTaxReportsByUser("unknown-user").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> service.getTaxReportsByUser(null));
        assertThrows(IllegalArgumentException.class, () -> service.getTaxReportsByUser("   "));
    }

    @Test
    @DisplayName("Given valid P&L metrics, When generateProfitLossReport is called, Then calculate win rate and net profit")
    void testGenerateProfitLossReportSuccess() {
        GenerateProfitLossRequest request = GenerateProfitLossRequest.builder()
                .userId("trader-99")
                .period(ReportPeriod.MONTHLY)
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 1, 31))
                .realizedPnl(new BigDecimal("15200.5000"))
                .unrealizedPnl(new BigDecimal("3400.0000"))
                .totalFeesPaid(new BigDecimal("200.5000"))
                .totalTrades(100)
                .winningTrades(65)
                .currency("EUR")
                .build();

        ProfitLossReportResponse response = service.generateProfitLossReport(request);
        assertNotNull(response);
        assertEquals("trader-99", response.getUserId());
        assertEquals(ReportPeriod.MONTHLY, response.getPeriod());
        assertEquals(100, response.getTotalTrades());
        assertEquals(65, response.getWinningTrades());
        assertEquals(35, response.getLosingTrades());
        assertEquals(new BigDecimal("65.00"), response.getWinRate());
        assertEquals(new BigDecimal("15000.0000"), response.getNetProfit());
        assertEquals("EUR", response.getCurrency());

        assertEquals(1, profitLossReportRepository.count());
    }

    @Test
    @DisplayName("Given zero trades, When generateProfitLossReport is called, Then win rate is 0.00")
    void testGenerateProfitLossReportZeroTrades() {
        GenerateProfitLossRequest request = GenerateProfitLossRequest.builder()
                .userId("trader-idle")
                .period(ReportPeriod.DAILY)
                .startDate(LocalDate.now())
                .endDate(LocalDate.now())
                .realizedPnl(BigDecimal.ZERO)
                .unrealizedPnl(BigDecimal.ZERO)
                .totalFeesPaid(BigDecimal.ZERO)
                .totalTrades(0)
                .winningTrades(0)
                .build();

        ProfitLossReportResponse response = service.generateProfitLossReport(request);
        assertEquals(new BigDecimal("0.00"), response.getWinRate());
    }

    @Test
    @DisplayName("Given null request or mandatory fields, When generateProfitLossReport is called, Then throw IllegalArgumentException")
    void testGenerateProfitLossReportNullChecks() {
        assertThrows(IllegalArgumentException.class, () -> service.generateProfitLossReport(null));
        assertThrows(IllegalArgumentException.class, () -> service.generateProfitLossReport(GenerateProfitLossRequest.builder().userId(null).build()));
        assertThrows(IllegalArgumentException.class, () -> service.generateProfitLossReport(GenerateProfitLossRequest.builder().userId("U").realizedPnl(null).build()));
        assertThrows(IllegalArgumentException.class, () -> service.generateProfitLossReport(GenerateProfitLossRequest.builder().userId("U").realizedPnl(BigDecimal.ZERO).totalFeesPaid(null).build()));
        assertThrows(IllegalArgumentException.class, () -> service.generateProfitLossReport(GenerateProfitLossRequest.builder().userId("U").realizedPnl(BigDecimal.ZERO).totalFeesPaid(BigDecimal.ZERO).totalTrades(null).build()));
        assertThrows(IllegalArgumentException.class, () -> service.generateProfitLossReport(GenerateProfitLossRequest.builder().userId("U").realizedPnl(BigDecimal.ZERO).totalFeesPaid(BigDecimal.ZERO).totalTrades(10).winningTrades(null).build()));
    }

    @Test
    @DisplayName("Given userId, When getProfitLossReportsByUser is called, Then return matching list")
    void testGetProfitLossReportsByUser() {
        GenerateProfitLossRequest req = GenerateProfitLossRequest.builder()
                .userId("user-pnl-1")
                .period(ReportPeriod.WEEKLY)
                .startDate(LocalDate.now().minusDays(7))
                .endDate(LocalDate.now())
                .realizedPnl(new BigDecimal("1000"))
                .totalFeesPaid(new BigDecimal("10"))
                .totalTrades(5)
                .winningTrades(4)
                .build();
        service.generateProfitLossReport(req);

        List<ProfitLossReportResponse> reports = service.getProfitLossReportsByUser("user-pnl-1");
        assertEquals(1, reports.size());
        assertEquals(ReportPeriod.WEEKLY, reports.get(0).getPeriod());

        assertTrue(service.getProfitLossReportsByUser("unknown").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> service.getProfitLossReportsByUser(null));
        assertThrows(IllegalArgumentException.class, () -> service.getProfitLossReportsByUser("   "));
    }

    @Test
    @DisplayName("Given institutional audit export request, When requestAuditExport is called, Then generate SHA-256 and exportId")
    void testRequestAuditExportSuccess() {
        RequestAuditExportRequest request = RequestAuditExportRequest.builder()
                .institutionName("Goldman Sachs")
                .requestedBy("Compliance Officer Doe")
                .exportFormat(ExportFormat.CSV)
                .reportType("INSTITUTIONAL_LEDGER_AUDIT")
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 3, 31))
                .recordCount(250000L)
                .build();

        InstitutionalAuditExportResponse response = service.requestAuditExport(request);
        assertNotNull(response);
        assertNotNull(response.getExportId());
        assertTrue(response.getExportId().startsWith("EXP-"));
        assertEquals("Goldman Sachs", response.getInstitutionName());
        assertEquals(ExportFormat.CSV, response.getExportFormat());
        assertEquals(ReportStatus.COMPLETED, response.getStatus());
        assertNotNull(response.getChecksumSha256());
        assertEquals(64, response.getChecksumSha256().length());
        assertTrue(response.getDownloadUrl().contains(response.getExportId()));

        assertEquals(1, institutionalAuditExportRepository.count());

        // Get audit export
        InstitutionalAuditExportResponse fetched = service.getAuditExport(response.getExportId());
        assertNotNull(fetched);
        assertEquals(response.getExportId(), fetched.getExportId());

        assertNull(service.getAuditExport("NON_EXISTENT_EXPORT"));
        assertThrows(IllegalArgumentException.class, () -> service.getAuditExport(null));
        assertThrows(IllegalArgumentException.class, () -> service.getAuditExport("   "));
    }

    @Test
    @DisplayName("Given null request or fields, When requestAuditExport is called, Then throw IllegalArgumentException")
    void testRequestAuditExportNullChecks() {
        assertThrows(IllegalArgumentException.class, () -> service.requestAuditExport(null));
        assertThrows(IllegalArgumentException.class, () -> service.requestAuditExport(RequestAuditExportRequest.builder().institutionName(null).build()));
        assertThrows(IllegalArgumentException.class, () -> service.requestAuditExport(RequestAuditExportRequest.builder().institutionName("I").requestedBy(null).build()));
        assertThrows(IllegalArgumentException.class, () -> service.requestAuditExport(RequestAuditExportRequest.builder().institutionName("I").requestedBy("R").exportFormat(null).build()));
        assertThrows(IllegalArgumentException.class, () -> service.requestAuditExport(RequestAuditExportRequest.builder().institutionName("I").requestedBy("R").exportFormat(ExportFormat.PDF).reportType(null).build()));
    }

    @Test
    @DisplayName("Given computeHash, When calculating hash or invalid inputs, Then handle accordingly")
    void testComputeHash() {
        String hash = service.computeHash("SHA-256", "testPayload");
        assertNotNull(hash);
        assertEquals(64, hash.length());

        String defaultHash = service.computeHash(null, "testPayload");
        assertEquals(hash, defaultHash);

        String blankHash = service.computeHash("   ", "testPayload");
        assertEquals(hash, blankHash);

        assertThrows(IllegalArgumentException.class, () -> service.computeHash("SHA-256", null));
        assertThrows(IllegalStateException.class, () -> service.computeHash("INVALID_ALGO_XYZ", "testPayload"));
    }
}
