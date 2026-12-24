package org.oenexa.oms.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Set;

/**
 * Enforces the OENEXA Golden Rule pre-trade compliance & risk gatekeeper check
 * before OMS routes parent or child orders to downstream exchanges/matching engines.
 */
@Service
public class PreTradeRiskComplianceGate {

    private static final Set<String> APPROVED_KYC_TIERS = Set.of("TIER1", "TIER2", "TIER3", "INSTITUTIONAL");

    @Value("${oenexa.oms.max-single-order-notional-usd:1000000.00}")
    private BigDecimal maxSingleOrderNotionalUsd = new BigDecimal("1000000.00");

    @Value("${oenexa.oms.max-risk-score-allowed:70}")
    private int maxRiskScoreAllowed = 70;

    public record PreTradeCheckRequest(
            String userId,
            String kycTier,
            boolean sanctionsCleared,
            boolean amlCleared,
            int riskScore,
            BigDecimal orderNotionalUsd
    ) {}

    public record PreTradeDecision(
            boolean approved,
            String reasonCode
    ) {}

    public PreTradeDecision evaluate(PreTradeCheckRequest request) {
        if (request == null || request.userId() == null || request.userId().isBlank()) {
            return new PreTradeDecision(false, "MISSING_IDENTITY");
        }
        String tier = request.kycTier() != null ? request.kycTier().trim().toUpperCase() : "";
        if (!APPROVED_KYC_TIERS.contains(tier)) {
            return new PreTradeDecision(false, "KYC_VERIFICATION_REQUIRED");
        }
        if (!request.sanctionsCleared()) {
            return new PreTradeDecision(false, "SANCTIONS_SCREENING_BLOCKED");
        }
        if (!request.amlCleared()) {
            return new PreTradeDecision(false, "AML_CLEARANCE_REQUIRED");
        }
        if (request.riskScore() > maxRiskScoreAllowed) {
            return new PreTradeDecision(false, "RISK_SCORE_EXCEEDED");
        }
        if (request.orderNotionalUsd() == null || request.orderNotionalUsd().compareTo(BigDecimal.ZERO) <= 0) {
            return new PreTradeDecision(false, "INVALID_ORDER_NOTIONAL");
        }
        if (request.orderNotionalUsd().compareTo(maxSingleOrderNotionalUsd) > 0) {
            return new PreTradeDecision(false, "ORDER_NOTIONAL_LIMIT_EXCEEDED");
        }
        return new PreTradeDecision(true, "APPROVED");
    }
}
