package org.oenexa.exchange.market.dto;

import org.oenexa.exchange.market.entity.ExchangeAccountStatus;
import org.oenexa.exchange.common.model.ExchangeId;
import java.math.BigDecimal;
import java.time.Instant;

public record ExchangeStatusDto(
    ExchangeId exchangeId,
    String exchangeName,
    String accountTier,
    BigDecimal makerFeeRate,
    BigDecimal takerFeeRate,
    Integer lastLatencyMs,
    ExchangeAccountStatus status,
    Boolean websocketConnected,
    String supportedSymbols,
    Instant updatedAt
) {}
