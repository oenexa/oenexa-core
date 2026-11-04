package org.oenexa.compliance.service;

import org.oenexa.compliance.dto.FraudScreeningRequest;
import org.oenexa.compliance.dto.FraudScreeningResponse;

import java.util.List;

public interface FraudDetectionService {
    FraudScreeningResponse screenForFraud(FraudScreeningRequest request);
    List<FraudScreeningResponse> getAssessmentsByCustomer(String customerId);
}
