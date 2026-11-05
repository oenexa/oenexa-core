package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record OnChainTransactionEvaluationRequest(
        @NotBlank(message = "Transaction hash is required")
        String transactionHash,

        @NotBlank(message = "Network is required")
        String network,

        @NotBlank(message = "Asset symbol is required")
        String assetSymbol,

        @NotBlank(message = "From address is required")
        String fromAddress,

        @NotBlank(message = "To address is required")
        String toAddress,

        @NotNull(message = "Amount is required")
        @Positive(message = "Amount must be positive")
        Double amount,

        @NotNull(message = "USD value is required")
        Double usdValue,

        String customerId
) {}
