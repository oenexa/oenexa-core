package org.oenexa.ledger.dto;

import lombok.Builder;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Builder
public record LedgerJournalResponse(
        String journalUuid,
        String transactionType,
        String referenceId,
        String referenceType,
        String currency,
        BigDecimal totalDebit,
        BigDecimal totalCredit,
        String status,
        String description,
        LocalDateTime postedAt,
        List<LedgerEntryResponse> lines
) {}
