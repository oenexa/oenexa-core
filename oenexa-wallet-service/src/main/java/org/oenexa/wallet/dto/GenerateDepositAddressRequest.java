package org.oenexa.wallet.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record GenerateDepositAddressRequest(
        @NotNull(message = "User ID is required")
        Long userId,

        @NotBlank(message = "Currency is required (e.g. USDT, BTC, ETH, SOL, BNB)")
        String currency,

        @NotBlank(message = "Blockchain network is required (e.g. TRC20, ERC20, BEP20, SOLANA, BITCOIN)")
        String blockchain,

        String label
) {}
