package org.oenexa.ledger.service;

import org.oenexa.ledger.dto.User5BalanceSummaryDto;
import org.oenexa.ledger.entity.LedgerAccountEntity;
import org.oenexa.ledger.entity.LedgerAccountEntity.AccountStatus;
import org.oenexa.ledger.entity.LedgerAccountEntity.AccountType;
import org.oenexa.ledger.entity.LedgerEntryEntity;
import org.oenexa.ledger.entity.LedgerEntryEntity.EntryDirection;
import org.oenexa.ledger.entity.LedgerJournalEntity;
import org.oenexa.ledger.repository.LedgerAccountRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Manages ledger chart-of-accounts initialization, 5-balance queries,
 * and atomic entry posting with before/after balance snapshots.
 */
@Service
public class LedgerAccountService {

    private static final Logger log = LoggerFactory.getLogger(LedgerAccountService.class);

    private static final List<String> PREMIER_ASSETS = List.of(
            "BTC", "ETH", "USDT", "USDC", "BNB", "SOL", "TRX", "XRP",
            "MATIC", "DOGE", "ADA", "AVAX", "DOT", "LINK", "ATOM"
    );

    private final LedgerAccountRepository accountRepository;

    public LedgerAccountService(LedgerAccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    @Transactional
    public void initDefaultAccountsIfEmpty() {
        if (accountRepository.count() > 0) {
            return;
        }
        log.info("Initializing system reserve and fee accounts across all 15 premier crypto assets");
        LocalDateTime now = LocalDateTime.now();
        List<LedgerAccountEntity> systemAccounts = new ArrayList<>();
        for (String curr : PREMIER_ASSETS) {
            systemAccounts.add(buildSystemAccount(AccountType.SYSTEM_RESERVE, curr, new BigDecimal("10000000.000000000000000000"), now));
            systemAccounts.add(buildSystemAccount(AccountType.SYSTEM_FEE, curr, BigDecimal.ZERO, now));
        }
        accountRepository.saveAll(systemAccounts);
        log.info("Seeded {} master ledger accounts successfully", systemAccounts.size());
    }

    @Transactional(readOnly = true)
    public User5BalanceSummaryDto getUserBalances(Long userId, String currency) {
        String curr = currency.trim().toUpperCase(Locale.ROOT);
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

    @Transactional(readOnly = true)
    public List<User5BalanceSummaryDto> getAllUserBalances(Long userId) {
        List<LedgerAccountEntity> userAccounts = accountRepository.findByUserId(userId);
        Set<String> currencies = new LinkedHashSet<>();
        for (LedgerAccountEntity account : userAccounts) {
            currencies.add(account.getCurrency());
        }
        List<User5BalanceSummaryDto> summaries = new ArrayList<>(currencies.size());
        for (String curr : currencies) {
            summaries.add(getUserBalances(userId, curr));
        }
        return summaries;
    }

    public LedgerAccountEntity getOrCreateAccount(Long userId, AccountType type, String currency) {
        return accountRepository.findByUserIdAndAccountTypeAndCurrency(userId, type, currency)
                .orElseGet(() -> {
                    LocalDateTime now = LocalDateTime.now();
                    return accountRepository.save(LedgerAccountEntity.builder()
                            .accountUuid(UUID.randomUUID().toString())
                            .userId(userId)
                            .accountType(type)
                            .currency(currency)
                            .balance(BigDecimal.ZERO)
                            .status(AccountStatus.ACTIVE)
                            .createdAt(now)
                            .updatedAt(now)
                            .build());
                });
    }

    public LedgerAccountEntity getOrCreateSystemAccount(AccountType type, String currency) {
        return accountRepository.findByUserIdIsNullAndAccountTypeAndCurrency(type, currency)
                .orElseGet(() -> accountRepository.save(buildSystemAccount(
                        type, currency, new BigDecimal("10000000.000000000000000000"), LocalDateTime.now())));
    }

    public BigDecimal postAccountEntry(
            LedgerJournalEntity journal,
            LedgerAccountEntity account,
            EntryDirection direction,
            BigDecimal amount,
            LocalDateTime now
    ) {
        BigDecimal before = account.getBalance();
        BigDecimal after = direction == EntryDirection.CREDIT
                ? before.add(amount)
                : before.subtract(amount);
        account.setBalance(after);
        account.setUpdatedAt(now);
        accountRepository.save(account);

        journal.getEntries().add(LedgerEntryEntity.builder()
                .entryUuid(UUID.randomUUID().toString())
                .journal(journal)
                .account(account)
                .direction(direction)
                .amount(amount)
                .balanceBefore(before)
                .balanceAfter(after)
                .createdAt(now)
                .build());
        return after;
    }

    private BigDecimal getAccountBalance(Long userId, AccountType type, String currency) {
        return accountRepository.findByUserIdAndAccountTypeAndCurrency(userId, type, currency)
                .map(LedgerAccountEntity::getBalance)
                .orElse(BigDecimal.ZERO);
    }

    private static LedgerAccountEntity buildSystemAccount(
            AccountType type,
            String currency,
            BigDecimal initialBalance,
            LocalDateTime now
    ) {
        return LedgerAccountEntity.builder()
                .accountUuid(UUID.randomUUID().toString())
                .userId(null)
                .accountType(type)
                .currency(currency)
                .balance(initialBalance)
                .status(AccountStatus.ACTIVE)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }
}
