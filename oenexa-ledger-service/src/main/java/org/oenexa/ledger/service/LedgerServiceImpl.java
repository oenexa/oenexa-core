package org.oenexa.ledger.service;

import jakarta.annotation.PostConstruct;
import org.oenexa.ledger.dto.*;
import org.oenexa.ledger.kafka.LedgerEventPublisher;
import org.oenexa.ledger.repository.LedgerAccountRepository;
import org.oenexa.ledger.repository.LedgerEntryRepository;
import org.oenexa.ledger.repository.LedgerJournalRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Primary LedgerService facade delegating chart-of-accounts, double-entry postings,
 * and reconciliation queries to dedicated single-responsibility services.
 */
@Service
public class LedgerServiceImpl implements LedgerService {

    private final LedgerAccountService accountService;
    private final LedgerPostingService postingService;
    private final LedgerQueryAndReconciliationService queryService;

    public LedgerServiceImpl(
            LedgerAccountRepository accountRepository,
            LedgerJournalRepository journalRepository,
            LedgerEntryRepository entryRepository,
            LedgerEventPublisher eventPublisher
    ) {
        this.accountService = new LedgerAccountService(accountRepository);
        this.queryService = new LedgerQueryAndReconciliationService(journalRepository);
        this.postingService = new LedgerPostingService(
                this.accountService, journalRepository, this.queryService, eventPublisher);
    }

    @Autowired
    public LedgerServiceImpl(
            LedgerAccountService accountService,
            LedgerPostingService postingService,
            LedgerQueryAndReconciliationService queryService
    ) {
        this.accountService = accountService;
        this.postingService = postingService;
        this.queryService = queryService;
    }

    @Override
    @PostConstruct
    @Transactional
    public void initDefaultAccountsIfEmpty() {
        accountService.initDefaultAccountsIfEmpty();
    }

    @Override
    @Transactional(readOnly = true)
    public User5BalanceSummaryDto getUserBalances(Long userId, String currency) {
        return accountService.getUserBalances(userId, currency);
    }

    @Override
    @Transactional(readOnly = true)
    public List<User5BalanceSummaryDto> getAllUserBalances(Long userId) {
        return accountService.getAllUserBalances(userId);
    }

    @Override
    @Transactional
    public LedgerJournalResponse recordDepositCredit(LedgerCreditRequest request) {
        return postingService.recordDepositCredit(request);
    }

    @Override
    @Transactional
    public LedgerJournalResponse recordWithdrawalDebit(LedgerDebitRequest request) {
        return postingService.recordWithdrawalDebit(request);
    }

    @Override
    @Transactional
    public LedgerJournalResponse recordTradeTransfer(LedgerTransferRequest request) {
        return postingService.recordTradeTransfer(request);
    }

    @Override
    @Transactional
    public LedgerJournalResponse lockBalance(LedgerLockRequest request) {
        return postingService.lockBalance(request);
    }

    @Override
    @Transactional
    public LedgerJournalResponse unlockBalance(LedgerLockRequest request) {
        return postingService.unlockBalance(request);
    }

    @Override
    @Transactional(readOnly = true)
    public AuditReconciliationResponse auditReconcile(String currency) {
        return queryService.auditReconcile(currency);
    }

    @Override
    @Transactional(readOnly = true)
    public List<LedgerJournalResponse> getJournals(String currency, String transactionType) {
        return queryService.getJournals(currency, transactionType);
    }
}
