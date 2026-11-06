package org.oenexa.wallet.dto;

import lombok.Builder;
import java.math.BigDecimal;
import java.util.List;

@Builder
public record RebalanceCustodyResponse(
        String currency,
        BigDecimal totalColdBalance,
        BigDecimal totalHotBalance,
        BigDecimal totalVaultBalance,
        BigDecimal coldRatio,
        BigDecimal hotRatio,
        boolean rebalanceRequired,
        String actionTaken,
        List<CustodySweepResponse> sweepsTriggered
) {}
