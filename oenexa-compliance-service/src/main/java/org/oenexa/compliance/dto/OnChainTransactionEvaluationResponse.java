package org.oenexa.compliance.dto;

import org.oenexa.common.constant.BlockchainRiskCategory;

import java.time.LocalDateTime;
import java.util.List;

public record OnChainTransactionEvaluationResponse(
        String evaluationId,
        String transactionHash,
        String network,
        int fromRiskScore,
        int toRiskScore,
        int compositeRiskScore,
        BlockchainRiskCategory riskCategory,
        ComplianceAction action,
        List<String> reasons,
        boolean requiresTravelRule,
        String travelRuleTransferId,
        String auditSignature,
        LocalDateTime evaluatedAt
) {}
