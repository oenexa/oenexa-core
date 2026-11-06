package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record GoldenRuleEvaluationRequest(
    @NotBlank(message = "Customer ID is required")
    String customerId,

    @NotBlank(message = "Financial action is required")
    String financialAction, // DEPOSIT, WITHDRAWAL, TRADING, TRANSFER, CARD_PAYMENT

    @NotNull(message = "Amount is required")
    BigDecimal amount,

    String currency,
    String walletAddress,
    String network,
    String deviceId,
    String correlationId,
    String counterpartyVasp
) {
    public GoldenRuleEvaluationRequest(
        String customerId,
        String financialAction,
        BigDecimal amount,
        String currency,
        String walletAddress,
        String network,
        String deviceId,
        String correlationId
    ) {
        this(customerId, financialAction, amount, currency, walletAddress, network, deviceId, correlationId, null);
    }
}
