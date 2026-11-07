package org.oenexa.wallet.dto;

import lombok.Builder;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Builder
public record CustodyVaultResponse(
        Long id,
        String vaultType,
        String currency,
        String blockchain,
        String address,
        String addressTag,
        BigDecimal balance,
        BigDecimal targetRatio,
        String securityType,
        String status,
        LocalDateTime lastSweepAt
) {}
