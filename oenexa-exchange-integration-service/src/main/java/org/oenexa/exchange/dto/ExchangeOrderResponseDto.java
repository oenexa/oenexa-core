package org.oenexa.exchange.dto;

import org.oenexa.exchange.entity.ExchangeId;
import org.oenexa.exchange.entity.ExchangeOrderStatus;
import org.oenexa.exchange.entity.OrderSide;
import org.oenexa.exchange.entity.OrderType;
import java.math.BigDecimal;
import java.time.Instant;

public record ExchangeOrderResponseDto(
    String clientOrderId,
    String exchangeOrderId,
    ExchangeId exchangeId,
    String symbol,
    OrderSide side,
    OrderType orderType,
    ExchangeOrderStatus status,
    BigDecimal price,
    BigDecimal quantity,
    BigDecimal executedQuantity,
    BigDecimal cumulativeQuoteQty,
    BigDecimal executedVwap,
    BigDecimal feesPaid,
    String message,
    Instant timestamp
) {}
