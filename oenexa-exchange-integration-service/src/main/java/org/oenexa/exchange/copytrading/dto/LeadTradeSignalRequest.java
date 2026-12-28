package org.oenexa.exchange.copytrading.dto;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.common.model.OrderSide;

import java.math.BigDecimal;

public record LeadTradeSignalRequest(
        String leadTraderId,
        ExchangeId exchangeId,
        String symbol,
        OrderSide side,
        BigDecimal leadQuantity,
        BigDecimal price
) {}
