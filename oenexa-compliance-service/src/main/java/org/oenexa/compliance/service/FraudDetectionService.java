package org.oenexa.compliance.service;

import org.oenexa.compliance.dto.AccountTakeoverEvaluationRequest;
import org.oenexa.compliance.dto.AccountTakeoverEvaluationResponse;
import org.oenexa.compliance.dto.FraudScreeningRequest;
import org.oenexa.compliance.dto.FraudScreeningResponse;
import org.oenexa.compliance.dto.TransactionFraudEvaluationRequest;
import org.oenexa.compliance.dto.TransactionFraudEvaluationResponse;

import java.util.List;

public interface FraudDetectionService {
    FraudScreeningResponse screenForFraud(FraudScreeningRequest request);
    List<FraudScreeningResponse> getAssessmentsByCustomer(String customerId);

    TransactionFraudEvaluationResponse evaluateTransactionFraud(TransactionFraudEvaluationRequest request);
    AccountTakeoverEvaluationResponse evaluateAccountTakeover(AccountTakeoverEvaluationRequest request);
    TransactionFraudEvaluationResponse getAssessmentById(String assessmentId);
}
