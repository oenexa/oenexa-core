package org.oenexa.ledger.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record LedgerTransferRequest(
        @NotNull(message = "Source user ID is required")
        Long fromUserId,

        @NotNull(message = "Destination user ID is required")
        Long toUserId,

        @NotBlank(message = "Currency is required")
        String currency,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.000000000000000001", message = "Amount must be strictly positive")
        BigDecimal amount,

        BigDecimal feeAmount,
        String referenceId,
        String referenceType,
        String description
) {}
