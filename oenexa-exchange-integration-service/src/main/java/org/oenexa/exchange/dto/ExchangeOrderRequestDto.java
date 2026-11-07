package org.oenexa.exchange.dto;

import org.oenexa.exchange.entity.OrderSide;
import org.oenexa.exchange.entity.OrderType;
import java.math.BigDecimal;

public record ExchangeOrderRequestDto(
    String clientOrderId,
    String symbol,
    OrderSide side,
    OrderType orderType,
    BigDecimal price,
    BigDecimal quantity
) {}
