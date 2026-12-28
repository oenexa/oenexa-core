package org.oenexa.exchange.assistant.dto;

import org.oenexa.exchange.common.model.ExchangeId;

import java.math.BigDecimal;

public record AssistantAnalysisRequest(
        String symbol,
        ExchangeId exchangeId,
        BigDecimal portfolioUsdt,
        RiskProfile riskProfile
) {}
