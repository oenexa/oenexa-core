package org.oenexa.exchange.dto;

import java.math.BigDecimal;

public record PriceLevelDto(
    BigDecimal price,
    BigDecimal quantity
) {}
