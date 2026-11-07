package org.oenexa.portfolio.dto;

import java.math.BigDecimal;
import java.util.List;

public record PortfolioSummaryDto(
    String userId,
    BigDecimal totalPortfolioValueUsd,
    BigDecimal totalCostBasisUsd,
    BigDecimal totalUnrealizedPnlUsd,
    BigDecimal totalUnrealizedPnlPercent,
    BigDecimal totalRealizedPnlUsd,
    List<AssetAllocationDto> allocations,
    List<PositionDto> positions
) {}
