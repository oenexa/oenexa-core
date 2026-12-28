package org.oenexa.exchange.copytrading.dto;

import org.oenexa.exchange.common.model.OrderSide;

import java.math.BigDecimal;

public record ReplicatedOrderResult(
        String subscriptionId,
        String followerUserId,
        String symbol,
        OrderSide side,
        BigDecimal executedQuantity,
        BigDecimal executionPrice,
        String exchangeOrderId,
        String status
) {}
