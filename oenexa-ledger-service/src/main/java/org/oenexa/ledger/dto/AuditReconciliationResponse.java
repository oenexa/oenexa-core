package org.oenexa.ledger.dto;

import lombok.Builder;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Builder
public record AuditReconciliationResponse(
        String currency,
        int totalJournalsChecked,
        BigDecimal totalDebits,
        BigDecimal totalCredits,
        BigDecimal discrepancy,
        boolean isBalanced,
        LocalDateTime timestamp
) {}
