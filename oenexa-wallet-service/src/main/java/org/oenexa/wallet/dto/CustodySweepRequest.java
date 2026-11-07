package org.oenexa.wallet.dto;

import lombok.Builder;
import java.math.BigDecimal;

@Builder
public record CustodySweepRequest(
        String sourceAddress,
        String sourceType,
        String destinationType,
        String currency,
        String blockchain,
        BigDecimal amount
) {}
