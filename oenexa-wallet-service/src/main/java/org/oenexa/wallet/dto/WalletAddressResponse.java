package org.oenexa.wallet.dto;

import org.oenexa.wallet.entity.WalletAddressEntity.AddressStatus;

import java.time.LocalDateTime;

public record WalletAddressResponse(
        Long id,
        Long walletId,
        Long userId,
        String currency,
        String blockchain,
        String address,
        String addressTag,
        String label,
        AddressStatus status,
        LocalDateTime createdAt
) {}
