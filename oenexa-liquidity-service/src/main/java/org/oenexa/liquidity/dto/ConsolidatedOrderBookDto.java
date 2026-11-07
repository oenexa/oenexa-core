package org.oenexa.liquidity.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ConsolidatedOrderBookDto(
    String symbol,
    List<ConsolidatedPriceLevelDto> bids,
    List<ConsolidatedPriceLevelDto> asks,
    BigDecimal bestBid,
    BigDecimal bestAsk,
    BigDecimal spread,
    Instant timestamp
) {}
