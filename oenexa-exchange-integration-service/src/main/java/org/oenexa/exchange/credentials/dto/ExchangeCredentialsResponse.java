package org.oenexa.exchange.credentials.dto;

import org.oenexa.exchange.credentials.entity.ExchangeCredentialsStatus;
import org.oenexa.exchange.common.model.ExchangeId;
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
