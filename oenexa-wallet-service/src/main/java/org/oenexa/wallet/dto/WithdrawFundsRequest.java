package org.oenexa.wallet.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record WithdrawFundsRequest(
        @NotNull(message = "User ID is required")
        Long userId,

        @NotBlank(message = "Currency is required")
        String currency,

        @NotBlank(message = "Blockchain network is required")
        String blockchain,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.00000001", message = "Amount must be strictly positive")
        BigDecimal amount,

        @NotBlank(message = "Destination address is required")
        String destinationAddress,

        String addressTag,

        String description
) {
}
