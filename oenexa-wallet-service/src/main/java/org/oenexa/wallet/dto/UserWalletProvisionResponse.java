package org.oenexa.wallet.dto;

import lombok.Builder;
import java.time.LocalDateTime;
import java.util.List;

@Builder
public record UserWalletProvisionResponse(
        Long userId,
        int provisionedAddressesCount,
        String status,
        List<UserWalletSummaryDto> wallets,
        LocalDateTime provisionedAt
) {}
