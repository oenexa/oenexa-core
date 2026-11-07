package org.oenexa.liquidity.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record LiquidityExecutionResult(
    String executionId,
    String clientOrderId,
    String symbol,
    String side,
    BigDecimal totalRequestedQty,
    BigDecimal totalExecutedQty,
    BigDecimal actualVwap,
    BigDecimal totalFeesPaid,
    String status,
    List<ChildOrderExecutionDto> childOrders,
    Long executionDurationMs,
    Instant timestamp
) {}
