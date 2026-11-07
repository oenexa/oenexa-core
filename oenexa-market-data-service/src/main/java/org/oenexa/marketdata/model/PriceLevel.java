package org.oenexa.marketdata.model;

import java.math.BigDecimal;

public record PriceLevel(
    BigDecimal price,
    BigDecimal quantity
) {}
