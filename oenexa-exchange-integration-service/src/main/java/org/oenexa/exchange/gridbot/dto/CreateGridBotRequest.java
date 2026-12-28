package org.oenexa.exchange.gridbot.dto;

import org.oenexa.exchange.gridbot.model.BotMode;

import java.math.BigDecimal;

public record CreateGridBotRequest(
        String name,
        String symbol,
        BigDecimal lowerPrice,
        BigDecimal upperPrice,
        Integer gridCount,
        BigDecimal totalInvestmentUsdt,
        BigDecimal stopLossPrice,
        BigDecimal takeProfitPrice,
        BigDecimal maxDailyLossUsdt,
        BotMode mode
) {}
