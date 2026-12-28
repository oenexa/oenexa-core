package org.oenexa.exchange.gridbot.dto;

import org.oenexa.exchange.gridbot.model.GridSide;

import java.math.BigDecimal;
import java.time.Instant;

public record GridFillDto(
        String id,
        String botId,
        int gridIndex,
        GridSide side,
        BigDecimal price,
        BigDecimal quantity,
        BigDecimal quoteValueUsdt,
        BigDecimal realizedProfitUsdt,
        String exchangeOrderId,
        Instant executedAt
) {}
