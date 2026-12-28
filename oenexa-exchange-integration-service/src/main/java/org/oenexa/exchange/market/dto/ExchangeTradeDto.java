package org.oenexa.exchange.market.dto;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.common.model.OrderSide;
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
