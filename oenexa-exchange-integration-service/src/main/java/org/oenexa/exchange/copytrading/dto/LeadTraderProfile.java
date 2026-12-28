package org.oenexa.exchange.copytrading.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record LeadTraderProfile(
        String traderId,
        String displayName,
        String strategyName,
        BigDecimal profitSharePercent,
        int followerCount,
        int replicatedTradesCount,
        boolean active,
        Instant registeredAt
) {}
