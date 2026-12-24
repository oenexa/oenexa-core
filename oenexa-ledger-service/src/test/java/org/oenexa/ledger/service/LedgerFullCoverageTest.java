package org.oenexa.ledger.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.ledger.dto.LedgerCreditRequest;
import org.oenexa.ledger.dto.LedgerDebitRequest;
import org.oenexa.ledger.dto.LedgerLockRequest;
import org.oenexa.ledger.dto.LedgerTransferRequest;
import org.oenexa.ledger.entity.LedgerAccountEntity.AccountType;
import org.oenexa.ledger.entity.LedgerEntryEntity;
import org.oenexa.ledger.entity.LedgerEntryEntity.EntryDirection;
import org.oenexa.ledger.entity.LedgerJournalEntity;
import org.oenexa.ledger.entity.LedgerJournalEntity.JournalTransactionType;
import org.oenexa.ledger.repository.LedgerJournalRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("oenexa-ledger-service: Edge Branches & Unbalanced Reconciliation for 100% JaCoCo")
class LedgerFullCoverageTest {

    @Autowired
    private LedgerPostingService postingService;

    @Autowired
    private LedgerAccountService accountService;

    @Autowired
    private LedgerQueryAndReconciliationService queryService;

    @Autowired
    private LedgerJournalRepository journalRepository;

    @Test
    @DisplayName("Given null optional fields on debit, transfer, unlock, new system currency, and unbalanced journal, then all fallback branches execute cleanly")
    void givenNullOptionalFieldsAndNewCurrency_whenInvoked_thenCoversAllBranches() {
        // 1. Brand-new currency creates system account via orElseGet
        var sysAcc = accountService.getOrCreateSystemAccount(AccountType.SYSTEM_RESERVE, "NEWCOIN");
        assertNotNull(sysAcc.getAccountUuid());

        // 2. Credit user 9001 on NEWCOIN, then exercise both null and non-null optional ref/desc/reason
        postingService.recordDepositCredit(new LedgerCreditRequest(
                9001L, "NEWCOIN", new BigDecimal("500.00"), null, null, null));

        var debitNull = postingService.recordWithdrawalDebit(new LedgerDebitRequest(
                9001L, "NEWCOIN", new BigDecimal("50.00"), null, null, null));
        assertTrue(debitNull.referenceId().startsWith("WTH-"));
        var debitCustom = postingService.recordWithdrawalDebit(new LedgerDebitRequest(
                9001L, "NEWCOIN", new BigDecimal("10.00"), "WTH-CUST-1", "CUSTOM_WTH", "Custom debit"));
        assertEquals("WTH-CUST-1", debitCustom.referenceId());

        var transferNull = postingService.recordTradeTransfer(new LedgerTransferRequest(
                9001L, 9002L, "NEWCOIN", new BigDecimal("100.00"), BigDecimal.ZERO, null, null, null));
        assertTrue(transferNull.referenceId().startsWith("TRD-"));
        var transferCustom = postingService.recordTradeTransfer(new LedgerTransferRequest(
                9001L, 9002L, "NEWCOIN", new BigDecimal("10.00"), BigDecimal.ZERO, "TRD-CUST-1", "CUSTOM_TRD", "Custom transfer"));
        assertEquals("TRD-CUST-1", transferCustom.referenceId());

        postingService.lockBalance(new LedgerLockRequest(9001L, "NEWCOIN", new BigDecimal("25.00"), null));
        var unlocked = postingService.unlockBalance(new LedgerLockRequest(9001L, "NEWCOIN", new BigDecimal("25.00"), null));
        assertNotNull(unlocked.journalUuid());

        // 3. toJournalResponse with entry.account == null + unbalanced reconciliation
        LedgerEntryEntity orphanEntry = LedgerEntryEntity.builder()
                .entryUuid(UUID.randomUUID().toString())
                .account(null)
                .direction(EntryDirection.DEBIT)
                .amount(BigDecimal.TEN)
                .balanceBefore(BigDecimal.ZERO)
                .balanceAfter(BigDecimal.TEN)
                .createdAt(LocalDateTime.now())
                .build();
        LedgerJournalEntity unbalanced = LedgerJournalEntity.builder()
                .journalUuid(UUID.randomUUID().toString())
                .transactionType(JournalTransactionType.DEPOSIT)
                .referenceId("UNBAL-" + UUID.randomUUID())
                .referenceType("TEST")
                .currency("ZEC")
                .totalDebit(new BigDecimal("10.00"))
                .totalCredit(new BigDecimal("5.00"))
                .status(LedgerJournalEntity.JournalStatus.POSTED)
                .postedAt(LocalDateTime.now())
                .description("Unbalanced test journal")
                .entries(List.of(orphanEntry))
                .build();
        var mapped = queryService.toJournalResponse(unbalanced);
        assertNotNull(mapped);

        // Persist unbalanced header (without orphan entry) to verify isBalanced == false
        unbalanced.setEntries(List.of());
        journalRepository.save(unbalanced);
        var recon = queryService.auditReconcile("ZEC");
        assertFalse(recon.isBalanced());
    }
}
