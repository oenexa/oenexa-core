package org.oenexa.settlement.service;

import org.oenexa.common.util.CryptoUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Performs deterministic double-entry reconciliation between post-trade settlement batches
 * and immutable ledger postings, generating a SHA3-256 reconciliation digest for auditability.
 */
@Service
public class SettlementReconciliationService {

    public record SettlementLeg(
            String tradeId,
            String currency,
            BigDecimal debitAmount,
            BigDecimal creditAmount
    ) {}

    public record ReconciliationResult(
            String batchId,
            boolean balanced,
            BigDecimal totalDebits,
            BigDecimal totalCredits,
            BigDecimal discrepancy,
            String sha3BatchDigest
    ) {}

    public ReconciliationResult reconcileBatch(String batchId, List<SettlementLeg> legs) {
        if (batchId == null || batchId.isBlank()) {
            throw new IllegalArgumentException("batchId is required");
        }
        if (legs == null || legs.isEmpty()) {
            throw new IllegalArgumentException("At least one settlement leg is required");
        }

        BigDecimal totalDebits = BigDecimal.ZERO;
        BigDecimal totalCredits = BigDecimal.ZERO;
        StringBuilder canonical = new StringBuilder(batchId.trim());

        for (SettlementLeg leg : legs) {
            if (leg == null || leg.currency() == null || leg.currency().isBlank()) {
                throw new IllegalArgumentException("Each settlement leg must specify a currency");
            }
            BigDecimal debit = leg.debitAmount() != null ? leg.debitAmount() : BigDecimal.ZERO;
            BigDecimal credit = leg.creditAmount() != null ? leg.creditAmount() : BigDecimal.ZERO;
            if (debit.compareTo(BigDecimal.ZERO) < 0 || credit.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Settlement leg amounts must not be negative");
            }
            totalDebits = totalDebits.add(debit);
            totalCredits = totalCredits.add(credit);
            canonical.append('|')
                    .append(leg.tradeId() != null ? leg.tradeId().trim() : "")
                    .append(':')
                    .append(leg.currency().trim().toUpperCase())
                    .append(':')
                    .append(debit.stripTrailingZeros().toPlainString())
                    .append(':')
                    .append(credit.stripTrailingZeros().toPlainString());
        }

        BigDecimal discrepancy = totalDebits.subtract(totalCredits).abs().setScale(8, RoundingMode.HALF_UP);
        boolean balanced = discrepancy.compareTo(BigDecimal.ZERO) == 0;
        String digest = CryptoUtils.sha3_256(canonical.toString());

        return new ReconciliationResult(
                batchId.trim(),
                balanced,
                totalDebits.setScale(8, RoundingMode.HALF_UP),
                totalCredits.setScale(8, RoundingMode.HALF_UP),
                discrepancy,
                digest
        );
    }
}
