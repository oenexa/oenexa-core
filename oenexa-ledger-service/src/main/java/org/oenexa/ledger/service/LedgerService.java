package org.oenexa.ledger.service;

import org.oenexa.ledger.dto.*;

import java.util.List;

public interface LedgerService {
    User5BalanceSummaryDto getUserBalances(Long userId, String currency);
    List<User5BalanceSummaryDto> getAllUserBalances(Long userId);
    LedgerJournalResponse recordDepositCredit(LedgerCreditRequest request);
    LedgerJournalResponse recordWithdrawalDebit(LedgerDebitRequest request);
    LedgerJournalResponse recordTradeTransfer(LedgerTransferRequest request);
    LedgerJournalResponse lockBalance(LedgerLockRequest request);
    LedgerJournalResponse unlockBalance(LedgerLockRequest request);
    AuditReconciliationResponse auditReconcile(String currency);
    List<LedgerJournalResponse> getJournals(String currency, String transactionType);
    void initDefaultAccountsIfEmpty();
}
