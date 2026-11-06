package org.oenexa.wallet.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record DepositFundsRequest(
        @NotNull(message = "User ID is required")
        Long userId,

        @NotBlank(message = "Currency is required (e.g. USDT, BTC, ETH, SOL, BNB)")
        String currency,

        @NotBlank(message = "Blockchain network is required (e.g. TRC20, ERC20, BEP20, SOLANA, BITCOIN)")
        String blockchain,

        @NotNull(message = "Deposit amount is required")
        @DecimalMin(value = "0.00000001", message = "Deposit amount must be strictly greater than zero")
        BigDecimal amount,

        String txHash,
        String fromAddress,
        String toAddress,
        String description
) {}
