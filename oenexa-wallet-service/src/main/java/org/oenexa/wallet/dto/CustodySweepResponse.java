package org.oenexa.wallet.dto;

import lombok.Builder;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Builder
public record CustodySweepResponse(
        String sweepUuid,
        String sourceAddress,
        String sourceType,
        String destinationAddress,
        String destinationType,
        String currency,
        String blockchain,
        BigDecimal amount,
        BigDecimal networkFee,
        String txHash,
        String status,
        LocalDateTime createdAt,
        LocalDateTime completedAt
) {}
