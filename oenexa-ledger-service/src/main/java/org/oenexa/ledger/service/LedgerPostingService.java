package org.oenexa.ledger.service;

import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.exception.InsufficientBalanceException;
import org.oenexa.ledger.dto.*;
import org.oenexa.ledger.entity.LedgerAccountEntity;
import org.oenexa.ledger.entity.LedgerAccountEntity.AccountType;
import org.oenexa.ledger.entity.LedgerEntryEntity.EntryDirection;
import org.oenexa.ledger.entity.LedgerJournalEntity;
import org.oenexa.ledger.entity.LedgerJournalEntity.JournalStatus;
import org.oenexa.ledger.entity.LedgerJournalEntity.JournalTransactionType;
import org.oenexa.ledger.kafka.LedgerEventPublisher;
import org.oenexa.ledger.repository.LedgerJournalRepository;
import org.oenexa.security.pqc.NativeSettlementPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Executes atomic double-entry ledger postings (deposits, withdrawals, trade transfers,
 * and order balance locks/unlocks) with idempotency protection and Kafka event publication.
 */
@Service
public class LedgerPostingService {

    private static final Logger log = LoggerFactory.getLogger(LedgerPostingService.class);

    private final LedgerAccountService accountService;
    private final LedgerJournalRepository journalRepository;
    private final LedgerQueryAndReconciliationService queryService;
    private final LedgerEventPublisher eventPublisher;

    @Autowired
    public LedgerPostingService(
            LedgerAccountService accountService,
            LedgerJournalRepository journalRepository,
            LedgerQueryAndReconciliationService queryService,
            @Autowired(required = false) LedgerEventPublisher eventPublisher
    ) {
        this.accountService = accountService;
        this.journalRepository = journalRepository;
        this.queryService = queryService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public LedgerJournalResponse recordDepositCredit(LedgerCreditRequest request) {
        requireSettlementAvailable(request.currency(), JournalTransactionType.DEPOSIT);
        requirePositiveAmount(request.amount(), "Deposit credit amount must be greater than zero");
        String refType = request.referenceType() != null ? request.referenceType() : "BLOCKCHAIN_DEPOSIT";
        Optional<LedgerJournalResponse> existing = queryService.findIdempotentJournal(request.referenceId(), refType);
        if (existing.isPresent()) {
            return existing.get();
        }

        String curr = normalizeCurrency(request.currency());
        log.info("Processing Deposit -> Ledger Credit of {} {} for user ID={}", request.amount(), curr, request.userId());

        LedgerAccountEntity userAccount = accountService.getOrCreateAccount(request.userId(), AccountType.USER_AVAILABLE, curr);
        LedgerAccountEntity systemReserve = accountService.getOrCreateSystemAccount(AccountType.SYSTEM_RESERVE, curr);
        LocalDateTime now = LocalDateTime.now();

        LedgerJournalEntity journal = buildJournal(
                JournalTransactionType.DEPOSIT,
                request.referenceId() != null ? request.referenceId() : "DEP-" + UUID.randomUUID().toString().substring(0, 8),
                refType,
                curr,
                request.amount(),
                request.description() != null ? request.description() : "Ledger credit for incoming deposit of " + request.amount() + " " + curr,
                now
        );

        accountService.postAccountEntry(journal, systemReserve, EntryDirection.DEBIT, request.amount(), now);
        BigDecimal userAfter = accountService.postAccountEntry(journal, userAccount, EntryDirection.CREDIT, request.amount(), now);
        LedgerJournalEntity savedJournal = journalRepository.save(journal);

        publishEvent(EventTopics.DEPOSIT_CREDIT, String.valueOf(request.userId()), Map.of(
                "journalUuid", savedJournal.getJournalUuid(),
                "userId", request.userId(),
                "currency", curr,
                "amount", request.amount(),
                "balanceAfter", userAfter,
                "referenceId", savedJournal.getReferenceId()
        ));
        return queryService.toJournalResponse(savedJournal);
    }

    @Transactional
    public LedgerJournalResponse recordWithdrawalDebit(LedgerDebitRequest request) {
        requireSettlementAvailable(request.currency(), JournalTransactionType.WITHDRAWAL);
        requirePositiveAmount(request.amount(), "Withdrawal debit amount must be greater than zero");
        String refType = request.referenceType() != null ? request.referenceType() : "BLOCKCHAIN_WITHDRAWAL";
        Optional<LedgerJournalResponse> existing = queryService.findIdempotentJournal(request.referenceId(), refType);
        if (existing.isPresent()) {
            return existing.get();
        }

        String curr = normalizeCurrency(request.currency());
        LedgerAccountEntity userAccount = accountService.getOrCreateAccount(request.userId(), AccountType.USER_AVAILABLE, curr);
        if (userAccount.getBalance().compareTo(request.amount()) < 0) {
            throw new InsufficientBalanceException("Insufficient available balance for withdrawal: required="
                    + request.amount() + ", available=" + userAccount.getBalance());
        }
        LedgerAccountEntity systemReserve = accountService.getOrCreateSystemAccount(AccountType.SYSTEM_RESERVE, curr);
        LocalDateTime now = LocalDateTime.now();

        LedgerJournalEntity journal = buildJournal(
                JournalTransactionType.WITHDRAWAL,
                request.referenceId() != null ? request.referenceId() : "WTH-" + UUID.randomUUID().toString().substring(0, 8),
                refType,
                curr,
                request.amount(),
                request.description() != null ? request.description() : "Ledger debit for withdrawal of " + request.amount() + " " + curr,
                now
        );

        BigDecimal userAfter = accountService.postAccountEntry(journal, userAccount, EntryDirection.DEBIT, request.amount(), now);
        accountService.postAccountEntry(journal, systemReserve, EntryDirection.CREDIT, request.amount(), now);
        LedgerJournalEntity savedJournal = journalRepository.save(journal);

        publishEvent(EventTopics.WITHDRAWAL_DEBIT, String.valueOf(request.userId()), Map.of(
                "journalUuid", savedJournal.getJournalUuid(),
                "userId", request.userId(),
                "currency", curr,
                "amount", request.amount(),
                "balanceAfter", userAfter,
                "referenceId", savedJournal.getReferenceId()
        ));
        return queryService.toJournalResponse(savedJournal);
    }

    @Transactional
    public LedgerJournalResponse recordTradeTransfer(LedgerTransferRequest request) {
        requirePositiveAmount(request.amount(), "Transfer amount must be greater than zero");
        String refType = request.referenceType() != null ? request.referenceType() : "TRADE_SETTLEMENT";
        Optional<LedgerJournalResponse> existing = queryService.findIdempotentJournal(request.referenceId(), refType);
        if (existing.isPresent()) {
            return existing.get();
        }

        String curr = normalizeCurrency(request.currency());
        BigDecimal fee = (request.feeAmount() != null && request.feeAmount().compareTo(BigDecimal.ZERO) > 0)
                ? request.feeAmount()
                : BigDecimal.ZERO;
        BigDecimal totalRequired = request.amount().add(fee);

        LedgerAccountEntity senderAccount = accountService.getOrCreateAccount(request.fromUserId(), AccountType.USER_AVAILABLE, curr);
        if (senderAccount.getBalance().compareTo(totalRequired) < 0) {
            throw new InsufficientBalanceException("Insufficient sender balance: required="
                    + totalRequired + ", available=" + senderAccount.getBalance());
        }
        LedgerAccountEntity recipientAccount = accountService.getOrCreateAccount(request.toUserId(), AccountType.USER_AVAILABLE, curr);
        LocalDateTime now = LocalDateTime.now();

        LedgerJournalEntity journal = buildJournal(
                JournalTransactionType.TRADE_TRANSFER,
                request.referenceId() != null ? request.referenceId() : "TRD-" + UUID.randomUUID().toString().substring(0, 8),
                refType,
                curr,
                totalRequired,
                request.description() != null ? request.description() : "Trade settlement transfer",
                now
        );

        accountService.postAccountEntry(journal, senderAccount, EntryDirection.DEBIT, totalRequired, now);
        accountService.postAccountEntry(journal, recipientAccount, EntryDirection.CREDIT, request.amount(), now);
        if (fee.compareTo(BigDecimal.ZERO) > 0) {
            LedgerAccountEntity feeAccount = accountService.getOrCreateSystemAccount(AccountType.SYSTEM_FEE, curr);
            accountService.postAccountEntry(journal, feeAccount, EntryDirection.CREDIT, fee, now);
        }

        LedgerJournalEntity savedJournal = journalRepository.save(journal);
        publishEvent(EventTopics.TRADE_TRANSFER, String.valueOf(request.fromUserId()), Map.of(
                "journalUuid", savedJournal.getJournalUuid(),
                "fromUserId", request.fromUserId(),
                "toUserId", request.toUserId(),
                "currency", curr,
                "amount", request.amount(),
                "fee", fee,
                "referenceId", savedJournal.getReferenceId()
        ));
        return queryService.toJournalResponse(savedJournal);
    }

    @Transactional
    public LedgerJournalResponse lockBalance(LedgerLockRequest request) {
        requirePositiveAmount(request.amount(), "Lock amount must be greater than zero");
        String curr = normalizeCurrency(request.currency());

        LedgerAccountEntity availableAccount = accountService.getOrCreateAccount(request.userId(), AccountType.USER_AVAILABLE, curr);
        if (availableAccount.getBalance().compareTo(request.amount()) < 0) {
            throw new InsufficientBalanceException("Insufficient available balance to lock: required="
                    + request.amount() + ", available=" + availableAccount.getBalance());
        }
        LedgerAccountEntity lockedAccount = accountService.getOrCreateAccount(request.userId(), AccountType.USER_LOCKED, curr);
        LocalDateTime now = LocalDateTime.now();

        LedgerJournalEntity journal = buildJournal(
                JournalTransactionType.BALANCE_LOCK,
                "LOCK-" + UUID.randomUUID().toString().substring(0, 8),
                "ORDER_LOCK",
                curr,
                request.amount(),
                request.reason() != null ? request.reason() : "Funds locked for order",
                now
        );

        BigDecimal avAfter = accountService.postAccountEntry(journal, availableAccount, EntryDirection.DEBIT, request.amount(), now);
        BigDecimal lockAfter = accountService.postAccountEntry(journal, lockedAccount, EntryDirection.CREDIT, request.amount(), now);
        LedgerJournalEntity savedJournal = journalRepository.save(journal);

        publishEvent(EventTopics.LEDGER_BALANCE_LOCKED, String.valueOf(request.userId()), Map.of(
                "userId", request.userId(),
                "currency", curr,
                "amount", request.amount(),
                "availableRemaining", avAfter,
                "lockedTotal", lockAfter
        ));
        return queryService.toJournalResponse(savedJournal);
    }

    @Transactional
    public LedgerJournalResponse unlockBalance(LedgerLockRequest request) {
        requirePositiveAmount(request.amount(), "Unlock amount must be greater than zero");
        String curr = normalizeCurrency(request.currency());

        LedgerAccountEntity lockedAccount = accountService.getOrCreateAccount(request.userId(), AccountType.USER_LOCKED, curr);
        if (lockedAccount.getBalance().compareTo(request.amount()) < 0) {
            throw new BusinessException("Amount to unlock exceeds current locked balance: requested="
                    + request.amount() + ", locked=" + lockedAccount.getBalance());
        }
        LedgerAccountEntity availableAccount = accountService.getOrCreateAccount(request.userId(), AccountType.USER_AVAILABLE, curr);
        LocalDateTime now = LocalDateTime.now();

        LedgerJournalEntity journal = buildJournal(
                JournalTransactionType.BALANCE_UNLOCK,
                "UNLOCK-" + UUID.randomUUID().toString().substring(0, 8),
                "ORDER_CANCEL",
                curr,
                request.amount(),
                request.reason() != null ? request.reason() : "Funds unlocked from order",
                now
        );

        BigDecimal lockAfter = accountService.postAccountEntry(journal, lockedAccount, EntryDirection.DEBIT, request.amount(), now);
        BigDecimal avAfter = accountService.postAccountEntry(journal, availableAccount, EntryDirection.CREDIT, request.amount(), now);
        LedgerJournalEntity savedJournal = journalRepository.save(journal);

        publishEvent(EventTopics.LEDGER_BALANCE_UNLOCKED, String.valueOf(request.userId()), Map.of(
                "userId", request.userId(),
                "currency", curr,
                "amount", request.amount(),
                "availableTotal", avAfter,
                "lockedRemaining", lockAfter
        ));
        return queryService.toJournalResponse(savedJournal);
    }

    private static void requirePositiveAmount(BigDecimal amount, String message) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(message);
        }
    }

    private static void requireSettlementAvailable(String currency, JournalTransactionType type) {
        if (NativeSettlementPolicy.isHeld(currency, null)) {
            log.warn("event=PQC_NATIVE_POSTING_REJECTED type={}", type);
            throw new BusinessException("Native ONXC settlement is unavailable", org.springframework.http.HttpStatus.BAD_REQUEST);
        }
    }

    private static String normalizeCurrency(String currency) {
        return currency.trim().toUpperCase(Locale.ROOT);
    }

    private static LedgerJournalEntity buildJournal(
            JournalTransactionType type,
            String referenceId,
            String referenceType,
            String currency,
            BigDecimal totalAmount,
            String description,
            LocalDateTime now
    ) {
        return LedgerJournalEntity.builder()
                .journalUuid(UUID.randomUUID().toString())
                .transactionType(type)
                .referenceId(referenceId)
                .referenceType(referenceType)
                .currency(currency)
                .totalDebit(totalAmount)
                .totalCredit(totalAmount)
                .status(JournalStatus.POSTED)
                .description(description)
                .postedAt(now)
                .build();
    }

    private void publishEvent(String eventType, String key, Object payload) {
        if (eventPublisher != null) {
            eventPublisher.publishLedgerEvent(
                    eventType,
                    PlatformEvent.create("oenexa-ledger-service", key,
                            UUID.randomUUID().toString(), eventType, payload)
            );
        }
    }
}
