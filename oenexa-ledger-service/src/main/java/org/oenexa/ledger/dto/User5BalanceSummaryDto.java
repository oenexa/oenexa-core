package org.oenexa.ledger.dto;

import lombok.Builder;
import java.math.BigDecimal;

@Builder
public record User5BalanceSummaryDto(
        Long userId,
        String currency,
        BigDecimal available,
        BigDecimal locked,
        BigDecimal pending,
        BigDecimal settlement,
        BigDecimal total
) {}
