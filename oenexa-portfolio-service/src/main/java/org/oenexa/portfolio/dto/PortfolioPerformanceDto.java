package org.oenexa.portfolio.dto;

import java.math.BigDecimal;

public record PortfolioPerformanceDto(
    String userId,
    BigDecimal totalProfitLossUsd,
    BigDecimal winRatePercent,
    String bestPerformingAsset,
    BigDecimal bestPerformingReturnPercent
) {}
