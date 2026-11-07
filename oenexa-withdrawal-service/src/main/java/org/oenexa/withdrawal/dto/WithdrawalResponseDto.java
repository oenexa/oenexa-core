package org.oenexa.withdrawal.dto;

import org.oenexa.withdrawal.entity.WithdrawalStatus;
import java.math.BigDecimal;
import java.time.Instant;

public record WithdrawalResponseDto(
    String id,
    String userId,
    String asset,
    String network,
    String destinationAddress,
    BigDecimal amount,
    BigDecimal fee,
    BigDecimal netAmount,
    WithdrawalStatus status,
    int riskScore,
    Boolean requiresAdminApproval,
    String adminApprovedBy,
    String rejectionReason,
    String txHash,
    int confirmations,
    int requiredConfirmations,
    Instant createdAt,
    Instant updatedAt
) {}
