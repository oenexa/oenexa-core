package org.oenexa.liquidity.dto;

import java.math.BigDecimal;

public record OrderSliceDto(
    String exchangeId,
    BigDecimal allocatedQuantity,
    BigDecimal allocationPercent,
    BigDecimal venuePrice,
    BigDecimal venueTakerFeeRate,
    BigDecimal venueEstimatedFee,
    Integer venueLatencyMs,
    Integer executionPriority
) {}
