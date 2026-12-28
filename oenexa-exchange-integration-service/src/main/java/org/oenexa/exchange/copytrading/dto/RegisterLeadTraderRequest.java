package org.oenexa.exchange.copytrading.dto;

import java.math.BigDecimal;

public record RegisterLeadTraderRequest(
        String traderId,
        String displayName,
        String strategyName,
        BigDecimal profitSharePercent
) {}
