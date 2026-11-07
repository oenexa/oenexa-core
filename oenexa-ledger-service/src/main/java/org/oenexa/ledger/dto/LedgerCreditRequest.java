package org.oenexa.ledger.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record LedgerCreditRequest(
        @NotNull(message = "User ID is required")
        Long userId,

        @NotBlank(message = "Currency is required")
        String currency,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.000000000000000001", message = "Amount must be strictly positive")
        BigDecimal amount,

        String referenceId,
        String referenceType,
        String description
) {}
