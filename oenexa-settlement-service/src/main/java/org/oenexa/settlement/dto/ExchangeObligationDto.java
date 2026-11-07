package org.oenexa.settlement.dto;

import org.oenexa.settlement.entity.ObligationStatus;
import java.math.BigDecimal;
import java.time.Instant;

public record ExchangeObligationDto(
    String exchangeId,
    String currency,
    BigDecimal netObligationAmount,
    ObligationStatus status,
    Instant updatedAt
) {}
