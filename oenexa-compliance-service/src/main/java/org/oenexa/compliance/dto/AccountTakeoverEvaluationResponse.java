package org.oenexa.compliance.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AccountTakeoverEvaluationResponse(
        String assessmentId,
        String customerId,
        int atoScore,
        FraudRiskTier riskTier,
        FraudAction action,
        boolean atoDetected,
        List<String> flaggedSignals,
        String auditSignature,
        LocalDateTime evaluatedAt
) {}
