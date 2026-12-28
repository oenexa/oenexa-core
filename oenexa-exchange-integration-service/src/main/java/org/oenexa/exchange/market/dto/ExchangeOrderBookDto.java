package org.oenexa.exchange.market.dto;

import org.oenexa.exchange.common.model.ExchangeId;
import java.time.Instant;
import java.util.List;

public record ExchangeOrderBookDto(
    ExchangeId exchangeId,
    String symbol,
    List<PriceLevelDto> bids,
    List<PriceLevelDto> asks,
    Instant timestamp
) {}
