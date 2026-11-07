package org.oenexa.liquidity.dto;

import java.math.BigDecimal;

public record ConsolidatedPriceLevelDto(
    BigDecimal price,
    BigDecimal quantity,
    String venue
) {}
