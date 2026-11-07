package org.oenexa.exchange.dto;

import org.oenexa.exchange.entity.ExchangeId;
import java.time.Instant;
import java.util.List;

public record ExchangeOrderBookDto(
    ExchangeId exchangeId,
    String symbol,
    List<PriceLevelDto> bids,
    List<PriceLevelDto> asks,
    Instant timestamp
) {}
