package org.oenexa.wallet.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PortfolioSummaryResponse(
        Long userId,
        BigDecimal totalEquityUsd,
        BigDecimal totalAvailableUsd,
        BigDecimal totalLockedUsd,
        List<PortfolioAssetSummaryDto> assets,
        LocalDateTime updatedAt
) {}
