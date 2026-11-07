package org.oenexa.portfolio.dto;

import java.math.BigDecimal;

public record AssetAllocationDto(
    String symbol,
    BigDecimal valuationUsd,
    BigDecimal percentage
) {}
