package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record TransactionFraudEvaluationRequest(
        @NotBlank(message = "Customer ID is required")
        String customerId,

        @NotBlank(message = "Transaction ID is required")
        String transactionId,

        @NotNull(message = "Amount is required")
        @PositiveOrZero(message = "Amount must be zero or positive")
        BigDecimal amount,

        String currency,
        String transactionType,
        String ipAddress,
        String deviceFingerprint,
        String cardBinCountry,
        String userCountry,
        int recentFailedAttemptsCount,
        long secondsSinceLastMfaChange,
        long secondsSinceLastPasswordReset,
        BigDecimal rolling1hVolume,
        BigDecimal average30dVolume,
        boolean isTorOrVpn,
        boolean isEmulatorOrRooted
) {
    public TransactionFraudEvaluationRequest(
            String customerId,
            String transactionId,
            BigDecimal amount,
            String currency,
            String transactionType,
            String ipAddress,
            String deviceFingerprint,
            String cardBinCountry,
            String userCountry
    ) {
        this(customerId, transactionId, amount, currency, transactionType,
                ipAddress, deviceFingerprint, cardBinCountry, userCountry,
                0, -1, -1, BigDecimal.ZERO, BigDecimal.ZERO, false, false);
    }
}
