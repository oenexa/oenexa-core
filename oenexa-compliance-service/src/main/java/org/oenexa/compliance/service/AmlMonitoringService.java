package org.oenexa.compliance.service;

import org.oenexa.compliance.dto.AmlAlertDto;
import org.oenexa.compliance.dto.AmlEvaluationRequest;

import java.util.List;

public interface AmlMonitoringService {
    AmlAlertDto evaluateTransaction(AmlEvaluationRequest request);
    AmlAlertDto fileSarReport(String alertId, String officerNotes);
    List<AmlAlertDto> getAlertsByCustomer(String customerId);
}
