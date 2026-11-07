package org.oenexa.exchange.dto;

import org.oenexa.exchange.entity.ExchangeId;
import java.math.BigDecimal;
import java.time.Instant;

public record ExchangeTickerDto(
    ExchangeId exchangeId,
    String symbol,
    BigDecimal price,
    BigDecimal bid,
    BigDecimal ask,
    BigDecimal high24h,
    BigDecimal low24h,
    BigDecimal volume24h,
    BigDecimal change24hPercent,
    Instant timestamp
) {}
