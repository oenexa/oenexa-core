package org.oenexa.exchange.copytrading.dto;

import java.math.BigDecimal;

public record SubscribeFollowerRequest(
        String followerUserId,
        String leadTraderId,
        BigDecimal allocatedUsdt,
        BigDecimal copyRatio,
        BigDecimal maxOrderUsdt
) {}
