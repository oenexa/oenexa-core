package org.oenexa.compliance.dto;

import org.oenexa.common.constant.FraudType;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record TransactionFraudEvaluationResponse(
        String assessmentId,
        String customerId,
        String transactionId,
        int fraudScore,
        FraudRiskTier riskTier,
        FraudAction action,
        FraudType primaryFraudType,
        List<String> flaggedSignals,
        Map<String, Integer> signalBreakdown,
        String auditSignature,
        LocalDateTime evaluatedAt
) {}
