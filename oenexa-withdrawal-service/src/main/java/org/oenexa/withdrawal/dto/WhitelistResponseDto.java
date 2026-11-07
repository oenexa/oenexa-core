package org.oenexa.withdrawal.dto;

import java.time.Instant;

public record WhitelistResponseDto(
    String id,
    String userId,
    String asset,
    String network,
    String address,
    String label,
    Boolean isActive,
    Instant createdAt
) {}
