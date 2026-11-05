package org.oenexa.compliance.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AmlEvaluationRequest(
    @NotBlank(message = "Customer ID is required")
    String customerId,

    @NotBlank(message = "Transaction ID is required")
    String transactionId,

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be positive")
    BigDecimal amount,

    @NotBlank(message = "Currency is required")
    String currency,

    String counterpartyJurisdiction,
    boolean isPepExposed,
    boolean isSanctionTarget,

    String counterpartyId,
    String transactionType,
    String sourceAccount,
    String destinationAccount,
    LocalDateTime timestamp
) {
    public AmlEvaluationRequest(
            String customerId,
            String transactionId,
            BigDecimal amount,
            String currency,
            String counterpartyJurisdiction,
            boolean isPepExposed,
            boolean isSanctionTarget
    ) {
        this(customerId, transactionId, amount, currency, counterpartyJurisdiction, isPepExposed, isSanctionTarget,
                null, "TRANSFER", null, null, null);
    }
}
