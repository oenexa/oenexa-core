package org.oenexa.exchange.trading.dto;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.trading.entity.ExchangeOrderStatus;
import org.oenexa.exchange.common.model.OrderSide;
import org.oenexa.exchange.common.model.OrderType;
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
