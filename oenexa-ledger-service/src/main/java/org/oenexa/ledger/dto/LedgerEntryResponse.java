package org.oenexa.ledger.dto;

import lombok.Builder;
import java.math.BigDecimal;

@Builder
public record LedgerEntryResponse(
        String entryUuid,
        String accountUuid,
        String accountType,
        String direction,
        BigDecimal amount,
        BigDecimal balanceBefore,
        BigDecimal balanceAfter
) {}
