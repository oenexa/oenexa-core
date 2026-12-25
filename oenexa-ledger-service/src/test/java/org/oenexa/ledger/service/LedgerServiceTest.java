package org.oenexa.ledger.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.event.EventTopics;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.exception.InsufficientBalanceException;
import org.oenexa.ledger.dto.*;
import org.oenexa.ledger.entity.LedgerAccountEntity;
import org.oenexa.ledger.entity.LedgerAccountEntity.AccountType;
import org.oenexa.ledger.kafka.FakeLedgerEventPublisher;
import org.oenexa.ledger.kafka.consumer.LedgerEventConsumer;
import org.oenexa.ledger.repository.LedgerAccountRepository;
import org.oenexa.ledger.repository.LedgerEntryRepository;
import org.oenexa.ledger.repository.LedgerJournalRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
@Transactional
@DisplayName("LedgerService Double-Entry Accounting Zero-Mock Tests")
class LedgerServiceTest {

    @Autowired
    private LedgerAccountRepository accountRepository;

    @Autowired
    private LedgerJournalRepository journalRepository;

    @Autowired
    private LedgerEntryRepository entryRepository;

    private FakeLedgerEventPublisher fakeEventPublisher;
    private LedgerService ledgerService;

    private static final Long SENDER_ID = 100001L;
    private static final Long RECIPIENT_ID = 100002L;

    @BeforeEach
    void setUp() {
        entryRepository.deleteAll();
        journalRepository.deleteAll();
        accountRepository.deleteAll();

        fakeEventPublisher = new FakeLedgerEventPublisher();
        ledgerService = new LedgerServiceImpl(
                accountRepository,
                journalRepository,
                entryRepository,
                fakeEventPublisher
        );
        ledgerService.initDefaultAccountsIfEmpty();
    }

    @Test
    @DisplayName("Given native settlement is on hold, When credit or debit is requested directly, Then no ledger records or events change")
    void rejectsNativePostings() {
        // Given
        long accounts = accountRepository.count();
        var credit = LedgerCreditRequest.builder().userId(SENDER_ID).currency(" onxc ").amount(BigDecimal.ONE).build();
        var debit = LedgerDebitRequest.builder().userId(SENDER_ID).currency("ONXC").amount(BigDecimal.ONE).build();

        // When
        assertThrows(BusinessException.class, () -> ledgerService.recordDepositCredit(credit));
        assertThrows(BusinessException.class, () -> ledgerService.recordWithdrawalDebit(debit));

        // Then
        assertEquals(accounts, accountRepository.count());
        assertEquals(0, journalRepository.count());
        assertEquals(0, entryRepository.count());
        assertTrue(fakeEventPublisher.getPublishedEvents().isEmpty());
    }

    @Test
    @DisplayName("Given queued native events, When either network field names ONXC, Then a non-native currency cannot bypass the hold")
    void holdsQueuedNativeEvents() {
        // Given
        var consumer = new LedgerEventConsumer(ledgerService, null);
        var funding = LedgerCreditRequest.builder().userId(SENDER_ID).currency("ETH").amount(BigDecimal.TEN)
                .referenceId("initial").build();
        ledgerService.recordDepositCredit(funding);
        fakeEventPublisher.clear();

        // When
        assertThrows(BusinessException.class, () -> consumer.handleDepositCompleted("""
                {"payload":{"userId":100001,"currency":"ETH","blockchain":" oenexa_pqc ","amount":"1","txHash":"native-a"}}
                """));
        assertThrows(BusinessException.class, () -> consumer.handleWithdrawalCompleted("""
                {"userId":100001,"currency":"ETH","network":"ONXC","amount":"1","txHash":"native-b"}
                """));

        // Then
        assertEquals(1, journalRepository.count());
        assertEquals(2, entryRepository.count());
        assertTrue(fakeEventPublisher.getPublishedEvents().isEmpty());
    }

    @Test
    @DisplayName("Given conflicting settlement metadata, When parsing a queued message, Then no credit is posted or acknowledged as successful")
    void deniesAmbiguousEvents() {
        // Given
        var consumer = new LedgerEventConsumer(ledgerService, new com.fasterxml.jackson.databind.ObjectMapper());
        var payment = """
                {"userId":100001,"currency":"ETH","amount":"2","txHash":"mixed"}
                """;
        var conflict = "{\"network\":\"ONXC\",\"payload\":" + payment + "}";
        var duplicate = payment.replace("\"ETH\"", "\"ONXC\",\"currency\":\"ETH\"");

        // When
        assertThrows(BusinessException.class, () -> consumer.handleDepositCompleted(conflict));
        assertThrows(BusinessException.class, () -> consumer.handleDepositCompleted(duplicate));
        assertThrows(BusinessException.class, () -> consumer.handleDepositCompleted(payment + "{}"));

        // Then
        assertEquals(0, journalRepository.count());
        assertTrue(fakeEventPublisher.getPublishedEvents().isEmpty());
    }

    @Test
    @DisplayName("Given non-native accounting events, When received, Then the ledger still posts balanced journals")
    void acceptsNonNativeEvents() {
        // Given
        var consumer = new LedgerEventConsumer(ledgerService, null);

        // When
        consumer.handleDepositCompleted("""
                {"userId":100001,"currency":"ETH","blockchain":"ETHEREUM","amount":"2","txHash":"eth-a"}
                """);
        consumer.handleWithdrawalCompleted("""
                {"payload":{"userId":100001,"currency":"ETH","network":"ETHEREUM","amount":"1","txHash":"eth-b"}}
                """);

        // Then
        assertEquals(2, journalRepository.count());
        assertEquals(4, entryRepository.count());
        assertEquals(2, fakeEventPublisher.getPublishedEvents().size());
    }

    @Test
    @DisplayName("Should initialize default system accounts across all 15 premier assets")
    void testInitDefaultAccounts() {
        List<LedgerAccountEntity> all = accountRepository.findAll();
        assertFalse(all.isEmpty());

        // Check BTC and USDT reserves and fee accounts
        assertTrue(all.stream().anyMatch(a -> a.getUserId() == null && a.getAccountType() == AccountType.SYSTEM_RESERVE && "BTC".equals(a.getCurrency())));
        assertTrue(all.stream().anyMatch(a -> a.getUserId() == null && a.getAccountType() == AccountType.SYSTEM_FEE && "USDT".equals(a.getCurrency())));
    }

    @Test
    @DisplayName("Should credit incoming deposit to user available account and debit system reserve with zero discrepancy")
    void testRecordDepositCredit() {
        BigDecimal depositAmount = new BigDecimal("1.500000000000000000");

        LedgerCreditRequest request = LedgerCreditRequest.builder()
                .userId(SENDER_ID)
                .currency("BTC")
                .amount(depositAmount)
                .referenceId("0xabc123depositTxHash")
                .referenceType("BLOCKCHAIN_DEPOSIT")
                .description("Bitcoin deposit confirmed")
                .build();

        // When
        LedgerJournalResponse journal = ledgerService.recordDepositCredit(request);

        // Then
        assertNotNull(journal);
        assertEquals("DEPOSIT", journal.transactionType());
        assertEquals("POSTED", journal.status());
        assertEquals(depositAmount, journal.totalDebit());
        assertEquals(depositAmount, journal.totalCredit());
        assertEquals(2, journal.lines().size());

        // Verify 5-balance summary
        User5BalanceSummaryDto balances = ledgerService.getUserBalances(SENDER_ID, "BTC");
        assertEquals(depositAmount, balances.available());
        assertEquals(BigDecimal.ZERO, balances.locked());
        assertEquals(BigDecimal.ZERO, balances.pending());
        assertEquals(BigDecimal.ZERO, balances.settlement());
        assertEquals(depositAmount, balances.total());

        // Verify Kafka event published
        assertTrue(fakeEventPublisher.getPublishedEvents().stream()
                .anyMatch(e -> EventTopics.DEPOSIT_CREDIT.equals(e.eventType())));
    }

    @Test
    @DisplayName("Should debit withdrawal from available balance and throw InsufficientBalanceException if funds lack")
    void testRecordWithdrawalDebit() {
        // Pre-fund user with 100 USDT
        ledgerService.recordDepositCredit(LedgerCreditRequest.builder()
                .userId(SENDER_ID)
                .currency("USDT")
                .amount(new BigDecimal("100.000000000000000000"))
                .build());

        // Withdraw 40 USDT
        BigDecimal withdrawAmount = new BigDecimal("40.000000000000000000");
        LedgerDebitRequest debitReq = LedgerDebitRequest.builder()
                .userId(SENDER_ID)
                .currency("USDT")
                .amount(withdrawAmount)
                .referenceId("WTH-001")
                .build();

        LedgerJournalResponse journal = ledgerService.recordWithdrawalDebit(debitReq);
        assertNotNull(journal);
        assertEquals("WITHDRAWAL", journal.transactionType());

        // Verify remaining available balance is 60 USDT
        User5BalanceSummaryDto balances = ledgerService.getUserBalances(SENDER_ID, "USDT");
        assertEquals(new BigDecimal("60.000000000000000000"), balances.available());

        // Attempting to withdraw 100 USDT should fail
        LedgerDebitRequest excessiveReq = LedgerDebitRequest.builder()
                .userId(SENDER_ID)
                .currency("USDT")
                .amount(new BigDecimal("100.000000000000000000"))
                .build();

        assertThrows(InsufficientBalanceException.class, () -> ledgerService.recordWithdrawalDebit(excessiveReq));
    }

    @Test
    @DisplayName("Should execute atomic trade transfer between users with maker/taker fee slice")
    void testRecordTradeTransferWithFee() {
        // Pre-fund sender with 500 USDT
        ledgerService.recordDepositCredit(LedgerCreditRequest.builder()
                .userId(SENDER_ID)
                .currency("USDT")
                .amount(new BigDecimal("500.000000000000000000"))
                .build());

        BigDecimal transferAmount = new BigDecimal("200.000000000000000000");
        BigDecimal feeAmount = new BigDecimal("0.500000000000000000");

        LedgerTransferRequest transferReq = LedgerTransferRequest.builder()
                .fromUserId(SENDER_ID)
                .toUserId(RECIPIENT_ID)
                .currency("USDT")
                .amount(transferAmount)
                .feeAmount(feeAmount)
                .referenceId("TRD-MATCH-999")
                .build();

        // When
        LedgerJournalResponse journal = ledgerService.recordTradeTransfer(transferReq);

        // Then
        assertNotNull(journal);
        assertEquals("TRADE_TRANSFER", journal.transactionType());
        assertEquals(new BigDecimal("200.500000000000000000"), journal.totalDebit());
        assertEquals(new BigDecimal("200.500000000000000000"), journal.totalCredit());
        assertEquals(3, journal.lines().size()); // Sender debit, Recipient credit, Fee credit

        // Verify sender: 500 - 200.5 = 299.5
        User5BalanceSummaryDto senderBal = ledgerService.getUserBalances(SENDER_ID, "USDT");
        assertEquals(new BigDecimal("299.500000000000000000"), senderBal.available());

        // Verify recipient: 200
        User5BalanceSummaryDto recBal = ledgerService.getUserBalances(RECIPIENT_ID, "USDT");
        assertEquals(new BigDecimal("200.000000000000000000"), recBal.available());
    }

    @Test
    @DisplayName("Should lock and unlock funds atomically between available and locked accounts")
    void testLockAndUnlockBalance() {
        // Pre-fund user with 10 ETH
        ledgerService.recordDepositCredit(LedgerCreditRequest.builder()
                .userId(SENDER_ID)
                .currency("ETH")
                .amount(new BigDecimal("10.000000000000000000"))
                .build());

        // Lock 4 ETH for limit order
        LedgerJournalResponse lockJournal = ledgerService.lockBalance(LedgerLockRequest.builder()
                .userId(SENDER_ID)
                .currency("ETH")
                .amount(new BigDecimal("4.000000000000000000"))
                .reason("Open Limit Order #101")
                .build());

        assertNotNull(lockJournal);
        assertEquals("BALANCE_LOCK", lockJournal.transactionType());

        User5BalanceSummaryDto lockedBal = ledgerService.getUserBalances(SENDER_ID, "ETH");
        assertEquals(new BigDecimal("6.000000000000000000"), lockedBal.available());
        assertEquals(new BigDecimal("4.000000000000000000"), lockedBal.locked());
        assertEquals(new BigDecimal("10.000000000000000000"), lockedBal.total());

        // Unlock 2.5 ETH
        LedgerJournalResponse unlockJournal = ledgerService.unlockBalance(LedgerLockRequest.builder()
                .userId(SENDER_ID)
                .currency("ETH")
                .amount(new BigDecimal("2.500000000000000000"))
                .reason("Partial Cancel Limit Order #101")
                .build());

        assertNotNull(unlockJournal);
        assertEquals("BALANCE_UNLOCK", unlockJournal.transactionType());

        User5BalanceSummaryDto finalBal = ledgerService.getUserBalances(SENDER_ID, "ETH");
        assertEquals(new BigDecimal("8.500000000000000000"), finalBal.available());
        assertEquals(new BigDecimal("1.500000000000000000"), finalBal.locked());
        assertEquals(new BigDecimal("10.000000000000000000"), finalBal.total());
    }

    @Test
    @DisplayName("Should perform Zero-Discrepancy mathematical audit reconciliation with discrepancy == 0")
    void testAuditReconciliation() {
        // Execute multiple deposits, transfers, locks, and withdrawals
        ledgerService.recordDepositCredit(LedgerCreditRequest.builder()
                .userId(SENDER_ID).currency("USDT").amount(new BigDecimal("1000.000000000000000000")).build());

        ledgerService.recordTradeTransfer(LedgerTransferRequest.builder()
                .fromUserId(SENDER_ID).toUserId(RECIPIENT_ID).currency("USDT")
                .amount(new BigDecimal("300.000000000000000000")).feeAmount(new BigDecimal("1.000000000000000000")).build());

        ledgerService.lockBalance(LedgerLockRequest.builder()
                .userId(SENDER_ID).currency("USDT").amount(new BigDecimal("150.000000000000000000")).build());

        ledgerService.recordWithdrawalDebit(LedgerDebitRequest.builder()
                .userId(RECIPIENT_ID).currency("USDT").amount(new BigDecimal("50.000000000000000000")).build());

        // When
        AuditReconciliationResponse audit = ledgerService.auditReconcile("USDT");

        // Then
        assertNotNull(audit);
        assertEquals("USDT", audit.currency());
        assertEquals(4, audit.totalJournalsChecked());
        assertTrue(audit.isBalanced());
        assertEquals(0, audit.discrepancy().compareTo(BigDecimal.ZERO));
        assertEquals(0, audit.totalDebits().compareTo(audit.totalCredits()));
    }

    @Test
    @DisplayName("Given duplicate referenceIds, filters, and invalid edge inputs, When ledger operations execute, Then enforce idempotency and validation")
    void testIdempotencyQueriesAndEdgeBranches() {
        // Idempotent repeat calls return original journal without double posting
        LedgerCreditRequest depReq = LedgerCreditRequest.builder()
                .userId(SENDER_ID).currency("usdt").amount(new BigDecimal("200.00")).referenceId("IDEM-DEP-1").build();
        LedgerJournalResponse dep1 = ledgerService.recordDepositCredit(depReq);
        LedgerJournalResponse dep2 = ledgerService.recordDepositCredit(depReq);
        assertEquals(dep1.journalUuid(), dep2.journalUuid());

        LedgerDebitRequest wthReq = LedgerDebitRequest.builder()
                .userId(SENDER_ID).currency("USDT").amount(new BigDecimal("50.00")).referenceId("IDEM-WTH-1").build();
        LedgerJournalResponse wth1 = ledgerService.recordWithdrawalDebit(wthReq);
        LedgerJournalResponse wth2 = ledgerService.recordWithdrawalDebit(wthReq);
        assertEquals(wth1.journalUuid(), wth2.journalUuid());

        LedgerTransferRequest trdReq = LedgerTransferRequest.builder()
                .fromUserId(SENDER_ID).toUserId(RECIPIENT_ID).currency("USDT")
                .amount(new BigDecimal("25.00")).feeAmount(BigDecimal.ZERO).referenceId("IDEM-TRD-1").build();
        LedgerJournalResponse trd1 = ledgerService.recordTradeTransfer(trdReq);
        LedgerJournalResponse trd2 = ledgerService.recordTradeTransfer(trdReq);
        assertEquals(trd1.journalUuid(), trd2.journalUuid());

        // getAllUserBalances & journal query variants & init idempotency & null audit currency default
        ledgerService.initDefaultAccountsIfEmpty();
        assertFalse(ledgerService.getAllUserBalances(SENDER_ID).isEmpty());
        assertFalse(ledgerService.getJournals(null, "DEPOSIT").isEmpty());
        assertFalse(ledgerService.getJournals(" ", " ").isEmpty());
        assertEquals("USDT", ledgerService.auditReconcile(null).currency());

        // Validation & insufficient balance / lock guards
        assertThrows(BusinessException.class, () -> ledgerService.recordDepositCredit(
                LedgerCreditRequest.builder().userId(SENDER_ID).currency("USDT").amount(BigDecimal.ZERO).build()));
        assertThrows(BusinessException.class, () -> ledgerService.recordWithdrawalDebit(
                LedgerDebitRequest.builder().userId(SENDER_ID).currency("USDT").amount(BigDecimal.ZERO).build()));
        assertThrows(BusinessException.class, () -> ledgerService.recordTradeTransfer(
                LedgerTransferRequest.builder().fromUserId(SENDER_ID).toUserId(RECIPIENT_ID).currency("USDT").amount(BigDecimal.ZERO).build()));
        assertThrows(InsufficientBalanceException.class, () -> ledgerService.recordTradeTransfer(
                LedgerTransferRequest.builder().fromUserId(SENDER_ID).toUserId(RECIPIENT_ID).currency("USDT").amount(new BigDecimal("9999.00")).build()));
        assertThrows(BusinessException.class, () -> ledgerService.lockBalance(
                LedgerLockRequest.builder().userId(SENDER_ID).currency("USDT").amount(BigDecimal.ZERO).build()));
        assertThrows(InsufficientBalanceException.class, () -> ledgerService.lockBalance(
                LedgerLockRequest.builder().userId(SENDER_ID).currency("USDT").amount(new BigDecimal("9999.00")).build()));
        assertThrows(BusinessException.class, () -> ledgerService.unlockBalance(
                LedgerLockRequest.builder().userId(SENDER_ID).currency("USDT").amount(BigDecimal.ZERO).build()));
        assertThrows(BusinessException.class, () -> ledgerService.unlockBalance(
                LedgerLockRequest.builder().userId(SENDER_ID).currency("USDT").amount(new BigDecimal("500.00")).build()));
    }
}
