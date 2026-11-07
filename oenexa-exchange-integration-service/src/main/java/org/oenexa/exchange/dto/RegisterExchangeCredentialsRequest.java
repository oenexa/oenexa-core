package org.oenexa.exchange.dto;

import org.oenexa.exchange.entity.ExchangeId;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record RegisterExchangeCredentialsRequest(
    @NotNull(message = "Exchange ID is required")
    ExchangeId exchangeId,

    @NotBlank(message = "Account label is required")
    String accountLabel,

    @NotBlank(message = "API key is required")
    String apiKey,

    @NotBlank(message = "API secret is required")
    String apiSecret,

    String passphrase,

    Boolean isTestnet
) {}
