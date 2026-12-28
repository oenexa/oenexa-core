package org.oenexa.exchange.trading.dto;

import org.oenexa.exchange.common.model.OrderSide;
import org.oenexa.exchange.common.model.OrderType;
import java.math.BigDecimal;

public record ExchangeOrderRequestDto(
    String clientOrderId,
    String symbol,
    OrderSide side,
    OrderType orderType,
    BigDecimal price,
    BigDecimal quantity
) {}
