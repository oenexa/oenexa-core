package org.oenexa.reporting.service;

import org.oenexa.reporting.dto.*;

import java.util.List;

public interface ReportService {

    TaxReportResponse generateTaxReport(GenerateTaxReportRequest request);

    List<TaxReportResponse> getTaxReportsByUser(String userId);

    ProfitLossReportResponse generateProfitLossReport(GenerateProfitLossRequest request);

    List<ProfitLossReportResponse> getProfitLossReportsByUser(String userId);

    InstitutionalAuditExportResponse requestAuditExport(RequestAuditExportRequest request);

    InstitutionalAuditExportResponse getAuditExport(String exportId);

    String computeHash(String algorithm, String input);

    void generateFinancialReport();

    void generateTaxReport();

    void generateComplianceReport();
}
