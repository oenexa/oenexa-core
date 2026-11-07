package org.oenexa.exchange.dto;

import org.oenexa.exchange.entity.ExchangeCredentialsStatus;
import org.oenexa.exchange.entity.ExchangeId;
import java.time.Instant;

public record ExchangeCredentialsResponse(
    String id,
    ExchangeId exchangeId,
    String accountLabel,
    String maskedApiKey,
    Boolean isTestnet,
    ExchangeCredentialsStatus status,
    Boolean tradingEnabled,
    Instant createdAt
) {}
