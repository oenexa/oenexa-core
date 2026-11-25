package org.oenexa.admin.dto;

import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;
import java.time.Instant;

public record AdminTransactionResponse(
        String transactionId,
        String userId,
        String asset,
        BigDecimal amount,
        String state,
        String reviewNote,
        String reviewedBy,
        Instant reviewedAt
) {
    public record ReviewRequest(
            @NotBlank(message = "userId is required") String userId,
            @NotBlank(message = "asset is required") String asset,
            BigDecimal amount,
            @NotBlank(message = "action is required") String action,
            @NotBlank(message = "reviewerId is required") String reviewerId,
            String note
    ) {
    }
}
