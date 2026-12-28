package org.oenexa.exchange.trading.dto;

import org.oenexa.exchange.common.model.ExchangeId;
import java.math.BigDecimal;

public record ExchangeBalanceDto(
    ExchangeId exchangeId,
    String asset,
    BigDecimal total,
    BigDecimal free,
    BigDecimal locked
) {}
