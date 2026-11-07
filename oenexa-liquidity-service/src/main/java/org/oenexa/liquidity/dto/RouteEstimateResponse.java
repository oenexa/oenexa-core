package org.oenexa.liquidity.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record RouteEstimateResponse(
    String routeId,
    String symbol,
    String side,
    BigDecimal requestedQuantity,
    BigDecimal estimatedVwap,
    BigDecimal effectiveTotalCost,
    BigDecimal totalEstimatedFees,
    BigDecimal estimatedSlippagePercent,
    BigDecimal priceImprovementUsd,
    List<OrderSliceDto> slices,
    Instant timestamp
) {}
