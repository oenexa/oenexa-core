package org.oenexa.exchange.dto;

import org.oenexa.exchange.entity.ExchangeId;
import org.oenexa.exchange.entity.OrderSide;
import java.math.BigDecimal;
import java.time.Instant;

public record ExchangeTradeDto(
    String tradeId,
    ExchangeId exchangeId,
    String symbol,
    BigDecimal price,
    BigDecimal quantity,
    OrderSide side,
    Instant timestamp
) {}
