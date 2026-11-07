package org.oenexa.liquidity.dto;

import java.math.BigDecimal;

public record ChildOrderExecutionDto(
    String childOrderId,
    String exchangeId,
    String status,
    BigDecimal allocatedQuantity,
    BigDecimal executedQuantity,
    BigDecimal executionPrice,
    BigDecimal feesPaid
) {}
