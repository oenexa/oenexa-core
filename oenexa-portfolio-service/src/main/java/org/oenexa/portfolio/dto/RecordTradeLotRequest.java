package org.oenexa.portfolio.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record RecordTradeLotRequest(
    @NotBlank String userId,
    @NotBlank String symbol,
    @NotBlank String side, // "BUY" or "SELL"
    @NotNull @DecimalMin("0.00000001") BigDecimal quantity,
    @NotNull @DecimalMin("0.00000001") BigDecimal priceUsd
) {}
