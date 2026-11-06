package org.oenexa.wallet.dto;

import java.math.BigDecimal;

public record NetworkFeeDto(
        String currency,
        String blockchain,
        String networkName,
        BigDecimal fee,
        BigDecimal minWithdrawal,
        Integer confirmations,
        Boolean memoRequired
) {
}
