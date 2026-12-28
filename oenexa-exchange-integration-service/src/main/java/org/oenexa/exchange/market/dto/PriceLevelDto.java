package org.oenexa.exchange.market.dto;

import java.math.BigDecimal;

public record PriceLevelDto(
    BigDecimal price,
    BigDecimal quantity
) {}
