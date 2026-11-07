package org.oenexa.liquidity.dto;

import java.math.BigDecimal;

public record LiquidityVenueDto(
    String exchangeId,
    String exchangeName,
    String status,
    BigDecimal makerFeeRate,
    BigDecimal takerFeeRate,
    Integer latencyMs,
    BigDecimal volume24hUsd,
    BigDecimal reliabilityScore
) {}
