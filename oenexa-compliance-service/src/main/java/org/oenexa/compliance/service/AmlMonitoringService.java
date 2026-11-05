package org.oenexa.compliance.service;

import org.oenexa.compliance.dto.AmlAlertDto;
import org.oenexa.compliance.dto.AmlDispositionRequest;
import org.oenexa.compliance.dto.AmlEvaluationRequest;
import org.oenexa.compliance.dto.AmlRuleDto;
import org.oenexa.compliance.dto.AmlTransactionIngestRequest;
import org.oenexa.compliance.dto.SarFilingRequest;
import org.oenexa.compliance.dto.SuspiciousActivityReportDto;

import java.util.List;

public interface AmlMonitoringService {
    AmlAlertDto evaluateTransaction(AmlEvaluationRequest request);
    AmlAlertDto ingestTransaction(AmlTransactionIngestRequest request);
    AmlAlertDto fileSarReport(String alertId, String officerNotes);
    SuspiciousActivityReportDto fileOfficialSar(SarFilingRequest request);
    AmlAlertDto updateDisposition(String alertId, AmlDispositionRequest request);
    List<AmlAlertDto> getAlerts(String status, String severity, String customerId);
    AmlAlertDto getAlertById(String alertId);
    List<AmlAlertDto> getAlertsByCustomer(String customerId);
    List<SuspiciousActivityReportDto> getAllSars();
    SuspiciousActivityReportDto getSarById(String sarId);
    String exportSarXml(String sarId);
    List<AmlRuleDto> getActiveRules();
}
