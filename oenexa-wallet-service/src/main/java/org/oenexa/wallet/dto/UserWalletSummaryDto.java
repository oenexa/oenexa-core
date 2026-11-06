package org.oenexa.wallet.dto;

import lombok.Builder;
import java.time.LocalDateTime;

@Builder
public record UserWalletSummaryDto(
        Long walletId,
        String currency,
        String blockchain,
        String address,
        String addressTag,
        String status,
        LocalDateTime createdAt
) {}
