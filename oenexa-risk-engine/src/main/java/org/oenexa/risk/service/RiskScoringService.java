package org.oenexa.risk.service;

import org.oenexa.risk.dto.MarginEvaluationRequest;
import org.oenexa.risk.dto.TransactionRiskRequest;
import org.oenexa.risk.dto.WithdrawalRiskRequest;
import org.oenexa.risk.model.MarginHealthReport;
import org.oenexa.risk.model.RiskAssessment;

public interface RiskScoringService {

    /**
     * Evaluates transaction risk score, factors, and recommendation.
     */
    RiskAssessment evaluateTransactionRisk(TransactionRiskRequest request);

    /**
     * Evaluates cryptocurrency/fiat withdrawal risk score and recommendation.
     */
    RiskAssessment evaluateWithdrawalRisk(WithdrawalRiskRequest request);

    /**
     * Evaluates margin position health, debt-to-equity ratio, and triggers liquidation alerts.
     */
    MarginHealthReport evaluateMarginHealth(MarginEvaluationRequest request);

    /**
     * Legacy void hooks maintained for backward compatibility.
     */
    void calculateLoginRisk();
    void calculateTransactionRisk();
    void calculateWithdrawalRisk();
}
