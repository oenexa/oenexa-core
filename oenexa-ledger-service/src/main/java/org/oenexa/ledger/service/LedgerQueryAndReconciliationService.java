package org.oenexa.ledger.service;

import org.oenexa.ledger.dto.AuditReconciliationResponse;
import org.oenexa.ledger.dto.LedgerEntryResponse;
import org.oenexa.ledger.dto.LedgerJournalResponse;
import org.oenexa.ledger.entity.LedgerJournalEntity;
import org.oenexa.ledger.entity.LedgerJournalEntity.JournalTransactionType;
import org.oenexa.ledger.repository.LedgerJournalRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Handles ledger journal queries, idempotency lookup, and zero-discrepancy audit reconciliation.
 */
@Service
public class LedgerQueryAndReconciliationService {

    private final LedgerJournalRepository journalRepository;

    public LedgerQueryAndReconciliationService(LedgerJournalRepository journalRepository) {
        this.journalRepository = journalRepository;
    }

    @Transactional(readOnly = true)
    public Optional<LedgerJournalResponse> findIdempotentJournal(String referenceId, String referenceType) {
        if (referenceId == null || referenceId.isBlank()) {
            return Optional.empty();
        }
        return journalRepository.findByReferenceIdAndReferenceType(referenceId, referenceType)
                .stream()
                .findFirst()
                .map(this::toJournalResponse);
    }

    @Transactional(readOnly = true)
    public AuditReconciliationResponse auditReconcile(String currency) {
        String curr = currency != null ? currency.trim().toUpperCase(Locale.ROOT) : "USDT";
        List<LedgerJournalEntity> journals = journalRepository.findByCurrency(curr);
        BigDecimal totalDebits = BigDecimal.ZERO;
        BigDecimal totalCredits = BigDecimal.ZERO;
        for (LedgerJournalEntity j : journals) {
            totalDebits = totalDebits.add(j.getTotalDebit());
            totalCredits = totalCredits.add(j.getTotalCredit());
        }
        BigDecimal discrepancy = totalDebits.subtract(totalCredits).abs();
        boolean balanced = discrepancy.compareTo(BigDecimal.ZERO) == 0;
        return AuditReconciliationResponse.builder()
                .currency(curr)
                .totalJournalsChecked(journals.size())
                .totalDebits(totalDebits)
                .totalCredits(totalCredits)
                .discrepancy(discrepancy)
                .isBalanced(balanced)
                .timestamp(LocalDateTime.now())
                .build();
    }

    @Transactional(readOnly = true)
    public List<LedgerJournalResponse> getJournals(String currency, String transactionType) {
        List<LedgerJournalEntity> list;
        if (currency != null && !currency.isBlank()) {
            list = journalRepository.findByCurrency(currency.trim().toUpperCase(Locale.ROOT));
        } else if (transactionType != null && !transactionType.isBlank()) {
            list = journalRepository.findByTransactionType(
                    JournalTransactionType.valueOf(transactionType.trim().toUpperCase(Locale.ROOT)));
        } else {
            list = journalRepository.findAll();
        }
        return list.stream().map(this::toJournalResponse).toList();
    }

    public LedgerJournalResponse toJournalResponse(LedgerJournalEntity j) {
        List<LedgerEntryResponse> lines = j.getEntries().stream()
                .map(e -> LedgerEntryResponse.builder()
                        .entryUuid(e.getEntryUuid())
                        .accountUuid(e.getAccount() != null ? e.getAccount().getAccountUuid() : null)
                        .accountType(e.getAccount() != null ? e.getAccount().getAccountType().name() : null)
                        .direction(e.getDirection().name())
                        .amount(e.getAmount())
                        .balanceBefore(e.getBalanceBefore())
                        .balanceAfter(e.getBalanceAfter())
                        .build())
                .toList();

        return LedgerJournalResponse.builder()
                .journalUuid(j.getJournalUuid())
                .transactionType(j.getTransactionType().name())
                .referenceId(j.getReferenceId())
                .referenceType(j.getReferenceType())
                .currency(j.getCurrency())
                .totalDebit(j.getTotalDebit())
                .totalCredit(j.getTotalCredit())
                .status(j.getStatus().name())
                .description(j.getDescription())
                .postedAt(j.getPostedAt())
                .lines(lines)
                .build();
    }
}
