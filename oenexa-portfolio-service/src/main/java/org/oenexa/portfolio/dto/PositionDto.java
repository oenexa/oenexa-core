package org.oenexa.portfolio.dto;

import java.math.BigDecimal;

public record PositionDto(
    String symbol,
    BigDecimal totalQuantity,
    BigDecimal averageEntryPriceUsd,
    BigDecimal totalCostBasisUsd,
    BigDecimal currentMarketPriceUsd,
    BigDecimal currentValuationUsd,
    BigDecimal unrealizedPnlUsd,
    BigDecimal unrealizedPnlPercent,
    BigDecimal realizedPnlUsd
) {}
