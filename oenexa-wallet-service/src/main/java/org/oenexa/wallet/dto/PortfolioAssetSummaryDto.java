package org.oenexa.wallet.dto;

import java.math.BigDecimal;

public record PortfolioAssetSummaryDto(
        String currency,
        BigDecimal available,
        BigDecimal locked,
        BigDecimal total,
        BigDecimal usdPrice,
        BigDecimal usdValue,
        BigDecimal percentageOfPortfolio
) {}
