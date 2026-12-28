package org.oenexa.exchange.assistant.dto;

import org.oenexa.exchange.common.model.ExchangeId;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record TradeRecommendationDto(
        String symbol,
        ExchangeId exchangeId,
        String action,
        BigDecimal confidenceScore,
        BigDecimal currentPrice,
        BigDecimal spreadBps,
        BigDecimal volatility24hPercent,
        BigDecimal orderBookImbalance,
        BigDecimal recommendedAllocationUsdt,
        BigDecimal recommendedQuantity,
        BigDecimal suggestedStopLoss,
        BigDecimal suggestedTakeProfit,
        List<String> rationale,
        Instant generatedAt
) {}
