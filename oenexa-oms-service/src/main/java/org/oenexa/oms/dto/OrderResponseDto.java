package org.oenexa.oms.dto;

import org.oenexa.oms.entity.OmsOrderStatus;
import org.oenexa.oms.entity.OrderSide;
import org.oenexa.oms.entity.OrderType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponseDto(
    String orderId,
    String clientOrderId,
    String userId,
    String symbol,
    OrderSide side,
    OrderType orderType,
    OmsOrderStatus status,
    BigDecimal price,
    BigDecimal stopPrice,
    BigDecimal quantity,
    BigDecimal executedQuantity,
    BigDecimal remainingQuantity,
    BigDecimal executedVwap,
    BigDecimal totalFees,
    BigDecimal lockedAmount,
    String lockedCurrency,
    List<ChildOrderSummaryDto> childOrders,
    Instant createdAt,
    Instant updatedAt
) {}
