package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;

public record TransactionFraudEvaluationRequest(
        @NotBlank(message = "Customer ID is required")
        String customerId,

        @NotBlank(message = "Transaction ID is required")
        String transactionId,

        @PositiveOrZero(message = "Amount must be zero or positive")
        double amount,

        String currency,
        String transactionType,
        String ipAddress,
        String deviceFingerprint,
        String cardBinCountry,
        String userCountry,
        int recentFailedAttemptsCount,
        long secondsSinceLastMfaChange,
        long secondsSinceLastPasswordReset,
        double rolling1hVolume,
        double average30dVolume,
        boolean isTorOrVpn,
        boolean isEmulatorOrRooted
) {
    public TransactionFraudEvaluationRequest(
            String customerId,
            String transactionId,
            double amount,
            String currency,
            String transactionType,
            String ipAddress,
            String deviceFingerprint,
            String cardBinCountry,
            String userCountry
    ) {
        this(customerId, transactionId, amount, currency, transactionType,
                ipAddress, deviceFingerprint, cardBinCountry, userCountry,
                0, -1, -1, 0.0, 0.0, false, false);
    }
}
