package org.oenexa.exchange.copytrading.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record CopySubscription(
        String subscriptionId,
        String followerUserId,
        String leadTraderId,
        BigDecimal allocatedUsdt,
        BigDecimal copyRatio,
        BigDecimal maxOrderUsdt,
        boolean active,
        Instant createdAt
) {}
