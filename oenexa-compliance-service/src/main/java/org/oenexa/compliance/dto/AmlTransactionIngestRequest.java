package org.oenexa.compliance.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AmlTransactionIngestRequest(
    @NotBlank(message = "Transaction ID is required")
    String transactionId,

    @NotBlank(message = "Customer ID is required")
    String customerId,

    String counterpartyId,
    String counterpartyJurisdiction,

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be positive")
    BigDecimal amount,

    @NotBlank(message = "Currency is required")
    String currency,

    @NotBlank(message = "Transaction type is required")
    String transactionType,

    LocalDateTime timestamp
) {}
