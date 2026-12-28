package org.oenexa.exchange.gridbot.dto;

import org.oenexa.exchange.gridbot.model.BotMode;
import org.oenexa.exchange.gridbot.model.BotStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record GridBotSnapshot(
        String id,
        String name,
        String exchange,
        String symbol,
        BotMode mode,
        BotStatus status,
        BigDecimal lowerPrice,
        BigDecimal upperPrice,
        int gridCount,
        BigDecimal gridStep,
        BigDecimal totalInvestmentUsdt,
        BigDecimal stopLossPrice,
        BigDecimal takeProfitPrice,
        BigDecimal maxDailyLossUsdt,
        BigDecimal lastPrice,
        BigDecimal baseHeld,
        BigDecimal quoteAvailable,
        BigDecimal realizedPnlUsdt,
        BigDecimal dailyRealizedPnlUsdt,
        String dailyPnlDate,
        BigDecimal unrealizedPnlUsdt,
        int totalFills,
        Instant lastTickAt,
        String lastError,
        int consecutiveTickFailures,
        List<GridLevelDto> levels,
        List<GridFillDto> recentFills,
        Instant createdAt,
        Instant updatedAt
) {}
