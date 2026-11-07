package org.oenexa.ledger.service;

import jakarta.annotation.PostConstruct;
import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.exception.InsufficientBalanceException;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.ledger.dto.*;
import org.oenexa.ledger.entity.LedgerAccountEntity;
import org.oenexa.ledger.entity.LedgerAccountEntity.AccountStatus;
import org.oenexa.ledger.entity.LedgerAccountEntity.AccountType;
import org.oenexa.ledger.entity.LedgerEntryEntity;
import org.oenexa.ledger.entity.LedgerEntryEntity.EntryDirection;
import org.oenexa.ledger.entity.LedgerJournalEntity;
import org.oenexa.ledger.entity.LedgerJournalEntity.JournalStatus;
import org.oenexa.ledger.entity.LedgerJournalEntity.JournalTransactionType;
import org.oenexa.ledger.kafka.LedgerEventPublisher;
import org.oenexa.ledger.repository.LedgerAccountRepository;
import org.oenexa.ledger.repository.LedgerEntryRepository;
import org.oenexa.ledger.repository.LedgerJournalRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class LedgerServiceImpl implements LedgerService {

    private static final Logger log = LoggerFactory.getLogger(LedgerServiceImpl.class);

    private static final List<String> PREMIER_ASSETS = List.of(
            "BTC", "ETH", "USDT", "USDC", "BNB", "SOL", "TRX", "XRP",
            "MATIC", "DOGE", "ADA", "AVAX", "DOT", "LINK", "ATOM"
    );

    private final LedgerAccountRepository accountRepository;
    private final LedgerJournalRepository journalRepository;
    private final LedgerEntryRepository entryRepository;
    private final LedgerEventPublisher eventPublisher;

    public LedgerServiceImpl(LedgerAccountRepository accountRepository,
                             LedgerJournalRepository journalRepository,
                             LedgerEntryRepository entryRepository,
                             @Autowired(required = false) LedgerEventPublisher eventPublisher) {
        this.accountRepository = accountRepository;
        this.journalRepository = journalRepository;
        this.entryRepository = entryRepository;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @PostConstruct
    @Transactional
    public void initDefaultAccountsIfEmpty() {
        if (accountRepository.count() > 0) {
            return;
        }
        log.info("Initializing system reserve and fee accounts across all 15 premier crypto assets");
        LocalDateTime now = LocalDateTime.now();
        List<LedgerAccountEntity> systemAccounts = new ArrayList<>();

        for (String curr : PREMIER_ASSETS) {
            // Master System Reserve Account (Provides initial platform liquidity pool)
            systemAccounts.add(LedgerAccountEntity.builder()
                    .accountUuid(UUID.randomUUID().toString())
                    .userId(null)
                    .accountType(AccountType.SYSTEM_RESERVE)
                    .currency(curr)
                    .balance(new BigDecimal("10000000.000000000000000000"))
                    .status(AccountStatus.ACTIVE)
                    .createdAt(now)
                    .updatedAt(now)
                    .build());

            // Master Fee Accumulator Account
            systemAccounts.add(LedgerAccountEntity.builder()
                    .accountUuid(UUID.randomUUID().toString())
                    .userId(null)
                    .accountType(AccountType.SYSTEM_FEE)
                    .currency(curr)
                    .balance(BigDecimal.ZERO)
                    .status(AccountStatus.ACTIVE)
                    .createdAt(now)
                    .updatedAt(now)
                    .build());
        }

        accountRepository.saveAll(systemAccounts);
        log.info("Seeded {} master ledger accounts successfully", systemAccounts.size());
    }

    @Override
    @Transactional(readOnly = true)
    public User5BalanceSummaryDto getUserBalances(Long userId, String currency) {
        String curr = currency.trim().toUpperCase();
        BigDecimal available = getAccountBalance(userId, AccountType.USER_AVAILABLE, curr);
        BigDecimal locked = getAccountBalance(userId, AccountType.USER_LOCKED, curr);
        BigDecimal pending = getAccountBalance(userId, AccountType.USER_PENDING, curr);
        BigDecimal settlement = getAccountBalance(userId, AccountType.USER_SETTLEMENT, curr);
        BigDecimal total = available.add(locked).add(pending).add(settlement);

        return User5BalanceSummaryDto.builder()
                .userId(userId)
                .currency(curr)
                .available(available)
                .locked(locked)
                .pending(pending)
                .settlement(settlement)
                .total(total)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<User5BalanceSummaryDto> getAllUserBalances(Long userId) {
        List<LedgerAccountEntity> userAccounts = accountRepository.findByUserId(userId);
        Set<String> currencies = new HashSet<>();
        for (LedgerAccountEntity a : userAccounts) {
            currencies.add(a.getCurrency());
        }

        List<User5BalanceSummaryDto> list = new ArrayList<>();
        for (String curr : currencies) {
            list.add(getUserBalances(userId, curr));
        }
        return list;
    }

    @Override
    @Transactional
    public LedgerJournalResponse recordDepositCredit(LedgerCreditRequest request) {
        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Deposit credit amount must be greater than zero");
        }
        String curr = request.currency().trim().toUpperCase();
        log.info("Processing Deposit -> Ledger Credit of {} {} for user ID={}", request.amount(), curr, request.userId());

        LedgerAccountEntity userAccount = getOrCreateAccount(request.userId(), AccountType.USER_AVAILABLE, curr);
        LedgerAccountEntity systemReserve = getOrCreateSystemAccount(AccountType.SYSTEM_RESERVE, curr);

        LocalDateTime now = LocalDateTime.now();
        String journalUuid = UUID.randomUUID().toString();

        LedgerJournalEntity journal = LedgerJournalEntity.builder()
                .journalUuid(journalUuid)
                .transactionType(JournalTransactionType.DEPOSIT)
                .referenceId(request.referenceId() != null ? request.referenceId() : "DEP-" + UUID.randomUUID().toString().substring(0, 8))
                .referenceType(request.referenceType() != null ? request.referenceType() : "BLOCKCHAIN_DEPOSIT")
                .currency(curr)
                .totalDebit(request.amount())
                .totalCredit(request.amount())
                .status(JournalStatus.POSTED)
                .description(request.description() != null ? request.description() : "Ledger credit for incoming deposit of " + request.amount() + " " + curr)
                .postedAt(now)
                .build();

        // 1. Debit System Reserve
        BigDecimal resBefore = systemReserve.getBalance();
        BigDecimal resAfter = resBefore.subtract(request.amount());
        systemReserve.setBalance(resAfter);
        systemReserve.setUpdatedAt(now);
        accountRepository.save(systemReserve);

        LedgerEntryEntity debitEntry = LedgerEntryEntity.builder()
                .entryUuid(UUID.randomUUID().toString())
                .journal(journal)
                .account(systemReserve)
                .direction(EntryDirection.DEBIT)
                .amount(request.amount())
                .balanceBefore(resBefore)
                .balanceAfter(resAfter)
                .createdAt(now)
                .build();

        // 2. Credit User Available Account
        BigDecimal userBefore = userAccount.getBalance();
        BigDecimal userAfter = userBefore.add(request.amount());
        userAccount.setBalance(userAfter);
        userAccount.setUpdatedAt(now);
        accountRepository.save(userAccount);

        LedgerEntryEntity creditEntry = LedgerEntryEntity.builder()
                .entryUuid(UUID.randomUUID().toString())
                .journal(journal)
                .account(userAccount)
                .direction(EntryDirection.CREDIT)
                .amount(request.amount())
                .balanceBefore(userBefore)
                .balanceAfter(userAfter)
                .createdAt(now)
                .build();

        journal.getEntries().add(debitEntry);
        journal.getEntries().add(creditEntry);
        LedgerJournalEntity savedJournal = journalRepository.save(journal);

        // Publish deposit.credit event
        publishEvent(EventTopics.DEPOSIT_CREDIT, String.valueOf(request.userId()), Map.of(
                "journalUuid", journalUuid,
                "userId", request.userId(),
                "currency", curr,
                "amount", request.amount(),
                "balanceAfter", userAfter,
                "referenceId", journal.getReferenceId()
        ));

        return toJournalResponse(savedJournal);
    }

    @Override
    @Transactional
    public LedgerJournalResponse recordWithdrawalDebit(LedgerDebitRequest request) {
        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Withdrawal debit amount must be greater than zero");
        }
        String curr = request.currency().trim().toUpperCase();
        log.info("Processing Withdrawal -> Ledger Debit of {} {} for user ID={}", request.amount(), curr, request.userId());

        LedgerAccountEntity userAccount = getOrCreateAccount(request.userId(), AccountType.USER_AVAILABLE, curr);
        if (userAccount.getBalance().compareTo(request.amount()) < 0) {
            throw new InsufficientBalanceException("Insufficient available balance for withdrawal: required=" +
                    request.amount() + ", available=" + userAccount.getBalance());
        }

        LedgerAccountEntity systemReserve = getOrCreateSystemAccount(AccountType.SYSTEM_RESERVE, curr);

        LocalDateTime now = LocalDateTime.now();
        String journalUuid = UUID.randomUUID().toString();

        LedgerJournalEntity journal = LedgerJournalEntity.builder()
                .journalUuid(journalUuid)
                .transactionType(JournalTransactionType.WITHDRAWAL)
                .referenceId(request.referenceId() != null ? request.referenceId() : "WTH-" + UUID.randomUUID().toString().substring(0, 8))
                .referenceType(request.referenceType() != null ? request.referenceType() : "BLOCKCHAIN_WITHDRAWAL")
                .currency(curr)
                .totalDebit(request.amount())
                .totalCredit(request.amount())
                .status(JournalStatus.POSTED)
                .description(request.description() != null ? request.description() : "Ledger debit for withdrawal of " + request.amount() + " " + curr)
                .postedAt(now)
                .build();

        // 1. Debit User Account (Reduces User Balance)
        BigDecimal userBefore = userAccount.getBalance();
        BigDecimal userAfter = userBefore.subtract(request.amount());
        userAccount.setBalance(userAfter);
        userAccount.setUpdatedAt(now);
        accountRepository.save(userAccount);

        LedgerEntryEntity debitEntry = LedgerEntryEntity.builder()
                .entryUuid(UUID.randomUUID().toString())
                .journal(journal)
                .account(userAccount)
                .direction(EntryDirection.DEBIT)
                .amount(request.amount())
                .balanceBefore(userBefore)
                .balanceAfter(userAfter)
                .createdAt(now)
                .build();

        // 2. Credit System Reserve (Outbound Transit Pool)
        BigDecimal resBefore = systemReserve.getBalance();
        BigDecimal resAfter = resBefore.add(request.amount());
        systemReserve.setBalance(resAfter);
        systemReserve.setUpdatedAt(now);
        accountRepository.save(systemReserve);

        LedgerEntryEntity creditEntry = LedgerEntryEntity.builder()
                .entryUuid(UUID.randomUUID().toString())
                .journal(journal)
                .account(systemReserve)
                .direction(EntryDirection.CREDIT)
                .amount(request.amount())
                .balanceBefore(resBefore)
                .balanceAfter(resAfter)
                .createdAt(now)
                .build();

        journal.getEntries().add(debitEntry);
        journal.getEntries().add(creditEntry);
        LedgerJournalEntity savedJournal = journalRepository.save(journal);

        // Publish withdrawal.debit event
        publishEvent(EventTopics.WITHDRAWAL_DEBIT, String.valueOf(request.userId()), Map.of(
                "journalUuid", journalUuid,
                "userId", request.userId(),
                "currency", curr,
                "amount", request.amount(),
                "balanceAfter", userAfter,
                "referenceId", journal.getReferenceId()
        ));

        return toJournalResponse(savedJournal);
    }

    @Override
    @Transactional
    public LedgerJournalResponse recordTradeTransfer(LedgerTransferRequest request) {
        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Transfer amount must be greater than zero");
        }
        String curr = request.currency().trim().toUpperCase();
        log.info("Processing Trade -> Ledger Transfer of {} {} from user {} to user {}",
                request.amount(), curr, request.fromUserId(), request.toUserId());

        BigDecimal fee = (request.feeAmount() != null && request.feeAmount().compareTo(BigDecimal.ZERO) > 0)
                ? request.feeAmount()
                : BigDecimal.ZERO;
        BigDecimal totalRequired = request.amount().add(fee);

        LedgerAccountEntity senderAccount = getOrCreateAccount(request.fromUserId(), AccountType.USER_AVAILABLE, curr);
        if (senderAccount.getBalance().compareTo(totalRequired) < 0) {
            throw new InsufficientBalanceException("Insufficient sender balance: required=" + totalRequired + ", available=" + senderAccount.getBalance());
        }

        LedgerAccountEntity recipientAccount = getOrCreateAccount(request.toUserId(), AccountType.USER_AVAILABLE, curr);
        LocalDateTime now = LocalDateTime.now();
        String journalUuid = UUID.randomUUID().toString();

        LedgerJournalEntity journal = LedgerJournalEntity.builder()
                .journalUuid(journalUuid)
                .transactionType(JournalTransactionType.TRADE_TRANSFER)
                .referenceId(request.referenceId() != null ? request.referenceId() : "TRD-" + UUID.randomUUID().toString().substring(0, 8))
                .referenceType(request.referenceType() != null ? request.referenceType() : "TRADE_SETTLEMENT")
                .currency(curr)
                .totalDebit(totalRequired)
                .totalCredit(totalRequired)
                .status(JournalStatus.POSTED)
                .description(request.description() != null ? request.description() : "Trade settlement transfer")
                .postedAt(now)
                .build();

        // 1. Debit Sender
        BigDecimal senderBefore = senderAccount.getBalance();
        BigDecimal senderAfter = senderBefore.subtract(totalRequired);
        senderAccount.setBalance(senderAfter);
        senderAccount.setUpdatedAt(now);
        accountRepository.save(senderAccount);

        journal.getEntries().add(LedgerEntryEntity.builder()
                .entryUuid(UUID.randomUUID().toString())
                .journal(journal)
                .account(senderAccount)
                .direction(EntryDirection.DEBIT)
                .amount(totalRequired)
                .balanceBefore(senderBefore)
                .balanceAfter(senderAfter)
                .createdAt(now)
                .build());

        // 2. Credit Recipient
        BigDecimal recBefore = recipientAccount.getBalance();
        BigDecimal recAfter = recBefore.add(request.amount());
        recipientAccount.setBalance(recAfter);
        recipientAccount.setUpdatedAt(now);
        accountRepository.save(recipientAccount);

        journal.getEntries().add(LedgerEntryEntity.builder()
                .entryUuid(UUID.randomUUID().toString())
                .journal(journal)
                .account(recipientAccount)
                .direction(EntryDirection.CREDIT)
                .amount(request.amount())
                .balanceBefore(recBefore)
                .balanceAfter(recAfter)
                .createdAt(now)
                .build());

        // 3. Credit Fee if applicable
        if (fee.compareTo(BigDecimal.ZERO) > 0) {
            LedgerAccountEntity feeAccount = getOrCreateSystemAccount(AccountType.SYSTEM_FEE, curr);
            BigDecimal feeBefore = feeAccount.getBalance();
            BigDecimal feeAfter = feeBefore.add(fee);
            feeAccount.setBalance(feeAfter);
            feeAccount.setUpdatedAt(now);
            accountRepository.save(feeAccount);

            journal.getEntries().add(LedgerEntryEntity.builder()
                    .entryUuid(UUID.randomUUID().toString())
                    .journal(journal)
                    .account(feeAccount)
                    .direction(EntryDirection.CREDIT)
                    .amount(fee)
                    .balanceBefore(feeBefore)
                    .balanceAfter(feeAfter)
                    .createdAt(now)
                    .build());
        }

        LedgerJournalEntity savedJournal = journalRepository.save(journal);

        // Publish trade.transfer event
        publishEvent(EventTopics.TRADE_TRANSFER, String.valueOf(request.fromUserId()), Map.of(
                "journalUuid", journalUuid,
                "fromUserId", request.fromUserId(),
                "toUserId", request.toUserId(),
                "currency", curr,
                "amount", request.amount(),
                "fee", fee,
                "referenceId", journal.getReferenceId()
        ));

        return toJournalResponse(savedJournal);
    }

    @Override
    @Transactional
    public LedgerJournalResponse lockBalance(LedgerLockRequest request) {
        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Lock amount must be greater than zero");
        }
        String curr = request.currency().trim().toUpperCase();

        LedgerAccountEntity availableAccount = getOrCreateAccount(request.userId(), AccountType.USER_AVAILABLE, curr);
        if (availableAccount.getBalance().compareTo(request.amount()) < 0) {
            throw new InsufficientBalanceException("Insufficient available balance to lock: required=" +
                    request.amount() + ", available=" + availableAccount.getBalance());
        }

        LedgerAccountEntity lockedAccount = getOrCreateAccount(request.userId(), AccountType.USER_LOCKED, curr);
        LocalDateTime now = LocalDateTime.now();
        String journalUuid = UUID.randomUUID().toString();

        LedgerJournalEntity journal = LedgerJournalEntity.builder()
                .journalUuid(journalUuid)
                .transactionType(JournalTransactionType.BALANCE_LOCK)
                .referenceId("LOCK-" + UUID.randomUUID().toString().substring(0, 8))
                .referenceType("ORDER_LOCK")
                .currency(curr)
                .totalDebit(request.amount())
                .totalCredit(request.amount())
                .status(JournalStatus.POSTED)
                .description(request.reason() != null ? request.reason() : "Funds locked for order")
                .postedAt(now)
                .build();

        // 1. Debit Available
        BigDecimal avBefore = availableAccount.getBalance();
        BigDecimal avAfter = avBefore.subtract(request.amount());
        availableAccount.setBalance(avAfter);
        availableAccount.setUpdatedAt(now);
        accountRepository.save(availableAccount);

        journal.getEntries().add(LedgerEntryEntity.builder()
                .entryUuid(UUID.randomUUID().toString())
                .journal(journal)
                .account(availableAccount)
                .direction(EntryDirection.DEBIT)
                .amount(request.amount())
                .balanceBefore(avBefore)
                .balanceAfter(avAfter)
                .createdAt(now)
                .build());

        // 2. Credit Locked
        BigDecimal lockBefore = lockedAccount.getBalance();
        BigDecimal lockAfter = lockBefore.add(request.amount());
        lockedAccount.setBalance(lockAfter);
        lockedAccount.setUpdatedAt(now);
        accountRepository.save(lockedAccount);

        journal.getEntries().add(LedgerEntryEntity.builder()
                .entryUuid(UUID.randomUUID().toString())
                .journal(journal)
                .account(lockedAccount)
                .direction(EntryDirection.CREDIT)
                .amount(request.amount())
                .balanceBefore(lockBefore)
                .balanceAfter(lockAfter)
                .createdAt(now)
                .build());

        LedgerJournalEntity savedJournal = journalRepository.save(journal);
        publishEvent(EventTopics.LEDGER_BALANCE_LOCKED, String.valueOf(request.userId()), Map.of(
                "userId", request.userId(),
                "currency", curr,
                "amount", request.amount(),
                "availableRemaining", avAfter,
                "lockedTotal", lockAfter
        ));

        return toJournalResponse(savedJournal);
    }

    @Override
    @Transactional
    public LedgerJournalResponse unlockBalance(LedgerLockRequest request) {
        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Unlock amount must be greater than zero");
        }
        String curr = request.currency().trim().toUpperCase();

        LedgerAccountEntity lockedAccount = getOrCreateAccount(request.userId(), AccountType.USER_LOCKED, curr);
        if (lockedAccount.getBalance().compareTo(request.amount()) < 0) {
            throw new BusinessException("Amount to unlock exceeds current locked balance: requested=" +
                    request.amount() + ", locked=" + lockedAccount.getBalance());
        }

        LedgerAccountEntity availableAccount = getOrCreateAccount(request.userId(), AccountType.USER_AVAILABLE, curr);
        LocalDateTime now = LocalDateTime.now();
        String journalUuid = UUID.randomUUID().toString();

        LedgerJournalEntity journal = LedgerJournalEntity.builder()
                .journalUuid(journalUuid)
                .transactionType(JournalTransactionType.BALANCE_UNLOCK)
                .referenceId("UNLOCK-" + UUID.randomUUID().toString().substring(0, 8))
                .referenceType("ORDER_CANCEL")
                .currency(curr)
                .totalDebit(request.amount())
                .totalCredit(request.amount())
                .status(JournalStatus.POSTED)
                .description(request.reason() != null ? request.reason() : "Funds unlocked from order")
                .postedAt(now)
                .build();

        // 1. Debit Locked
        BigDecimal lockBefore = lockedAccount.getBalance();
        BigDecimal lockAfter = lockBefore.subtract(request.amount());
        lockedAccount.setBalance(lockAfter);
        lockedAccount.setUpdatedAt(now);
        accountRepository.save(lockedAccount);

        journal.getEntries().add(LedgerEntryEntity.builder()
                .entryUuid(UUID.randomUUID().toString())
                .journal(journal)
                .account(lockedAccount)
                .direction(EntryDirection.DEBIT)
                .amount(request.amount())
                .balanceBefore(lockBefore)
                .balanceAfter(lockAfter)
                .createdAt(now)
                .build());

        // 2. Credit Available
        BigDecimal avBefore = availableAccount.getBalance();
        BigDecimal avAfter = avBefore.add(request.amount());
        availableAccount.setBalance(avAfter);
        availableAccount.setUpdatedAt(now);
        accountRepository.save(availableAccount);

        journal.getEntries().add(LedgerEntryEntity.builder()
                .entryUuid(UUID.randomUUID().toString())
                .journal(journal)
                .account(availableAccount)
                .direction(EntryDirection.CREDIT)
                .amount(request.amount())
                .balanceBefore(avBefore)
                .balanceAfter(avAfter)
                .createdAt(now)
                .build());

        LedgerJournalEntity savedJournal = journalRepository.save(journal);
        publishEvent(EventTopics.LEDGER_BALANCE_UNLOCKED, String.valueOf(request.userId()), Map.of(
                "userId", request.userId(),
                "currency", curr,
                "amount", request.amount(),
                "availableTotal", avAfter,
                "lockedRemaining", lockAfter
        ));

        return toJournalResponse(savedJournal);
    }

    @Override
    @Transactional(readOnly = true)
    public AuditReconciliationResponse auditReconcile(String currency) {
        String curr = currency != null ? currency.trim().toUpperCase() : "USDT";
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

    @Override
    @Transactional(readOnly = true)
    public List<LedgerJournalResponse> getJournals(String currency, String transactionType) {
        List<LedgerJournalEntity> list;
        if (currency != null && !currency.isBlank()) {
            list = journalRepository.findByCurrency(currency.trim().toUpperCase());
        } else if (transactionType != null && !transactionType.isBlank()) {
            list = journalRepository.findByTransactionType(JournalTransactionType.valueOf(transactionType.toUpperCase()));
        } else {
            list = journalRepository.findAll();
        }
        return list.stream().map(this::toJournalResponse).toList();
    }

    private BigDecimal getAccountBalance(Long userId, AccountType type, String currency) {
        return accountRepository.findByUserIdAndAccountTypeAndCurrency(userId, type, currency)
                .map(LedgerAccountEntity::getBalance)
                .orElse(BigDecimal.ZERO);
    }

    private LedgerAccountEntity getOrCreateAccount(Long userId, AccountType type, String currency) {
        return accountRepository.findByUserIdAndAccountTypeAndCurrency(userId, type, currency)
                .orElseGet(() -> {
                    LocalDateTime now = LocalDateTime.now();
                    LedgerAccountEntity entity = LedgerAccountEntity.builder()
                            .accountUuid(UUID.randomUUID().toString())
                            .userId(userId)
                            .accountType(type)
                            .currency(currency)
                            .balance(BigDecimal.ZERO)
                            .status(AccountStatus.ACTIVE)
                            .createdAt(now)
                            .updatedAt(now)
                            .build();
                    return accountRepository.save(entity);
                });
    }

    private LedgerAccountEntity getOrCreateSystemAccount(AccountType type, String currency) {
        return accountRepository.findByUserIdIsNullAndAccountTypeAndCurrency(type, currency)
                .orElseGet(() -> {
                    LocalDateTime now = LocalDateTime.now();
                    LedgerAccountEntity entity = LedgerAccountEntity.builder()
                            .accountUuid(UUID.randomUUID().toString())
                            .userId(null)
                            .accountType(type)
                            .currency(currency)
                            .balance(new BigDecimal("10000000.000000000000000000"))
                            .status(AccountStatus.ACTIVE)
                            .createdAt(now)
                            .updatedAt(now)
                            .build();
                    return accountRepository.save(entity);
                });
    }

    private LedgerJournalResponse toJournalResponse(LedgerJournalEntity j) {
        List<LedgerEntryResponse> lines = (j.getEntries() != null)
                ? j.getEntries().stream().map(e -> LedgerEntryResponse.builder()
                .entryUuid(e.getEntryUuid())
                .accountUuid(e.getAccount() != null ? e.getAccount().getAccountUuid() : null)
                .accountType(e.getAccount() != null ? e.getAccount().getAccountType().name() : null)
                .direction(e.getDirection().name())
                .amount(e.getAmount())
                .balanceBefore(e.getBalanceBefore())
                .balanceAfter(e.getBalanceAfter())
                .build()).toList()
                : List.of();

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
