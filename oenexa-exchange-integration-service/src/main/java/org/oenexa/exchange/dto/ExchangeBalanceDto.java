package org.oenexa.exchange.dto;

import org.oenexa.exchange.entity.ExchangeId;
import java.math.BigDecimal;

public record ExchangeBalanceDto(
    ExchangeId exchangeId,
    String asset,
    BigDecimal total,
    BigDecimal free,
    BigDecimal locked
) {}
