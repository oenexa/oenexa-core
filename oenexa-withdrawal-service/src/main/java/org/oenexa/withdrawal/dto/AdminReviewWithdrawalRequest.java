package org.oenexa.withdrawal.dto;

import jakarta.validation.constraints.NotBlank;

public record AdminReviewWithdrawalRequest(
    @NotBlank String adminUserId,
    @NotBlank String decision, // "APPROVE" or "REJECT"
    String reason
) {}
