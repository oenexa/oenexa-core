package org.oenexa.wallet.service;

import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.exception.InsufficientBalanceException;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.wallet.dto.WalletBalanceResponse;
import org.oenexa.wallet.dto.WalletTransactionResponse;
import org.oenexa.wallet.dto.WalletTransferRequest;
import org.oenexa.wallet.dto.WalletTransferResponse;
import org.oenexa.wallet.entity.WalletBalanceEntity;
import org.oenexa.wallet.entity.WalletEntity;
import org.oenexa.wallet.entity.WalletEntity.WalletStatus;
import org.oenexa.wallet.entity.WalletTransactionEntity;
import org.oenexa.wallet.entity.WalletTransactionEntity.TransactionStatus;
import org.oenexa.wallet.entity.WalletTransactionEntity.TransactionType;
import org.oenexa.wallet.repository.WalletBalanceRepository;
import org.oenexa.wallet.repository.WalletRepository;
import org.oenexa.wallet.repository.WalletTransactionRepository;
import org.oenexa.wallet.service.helper.WalletAssetPolicyHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Handles atomic balance credits, locks/unlocks, internal wallet transfers, and transaction queries.
 */
@Service
public class WalletTransferAndLockService {

    private final WalletRepository walletRepository;
    private final WalletBalanceRepository walletBalanceRepository;
    private final WalletTransactionRepository walletTransactionRepository;
    private final WalletAssetPolicyHelper helper;

    public WalletTransferAndLockService(
            WalletRepository walletRepository,
            WalletBalanceRepository walletBalanceRepository,
            WalletTransactionRepository walletTransactionRepository,
            WalletAssetPolicyHelper helper
    ) {
        this.walletRepository = walletRepository;
        this.walletBalanceRepository = walletBalanceRepository;
        this.walletTransactionRepository = walletTransactionRepository;
        this.helper = helper;
    }

    @Transactional
    public void addBalance(Long userId, String currency, BigDecimal amount) {
        String curr = currency.trim().toUpperCase(Locale.ROOT);
        WalletEntity wallet = helper.resolveOrCreateSpotWallet(walletRepository, userId, curr);
        wallet.setBalance(wallet.getBalance().add(amount));
        wallet.setUpdatedAt(LocalDateTime.now());
        WalletEntity saved = walletRepository.save(wallet);

        WalletBalanceEntity balance = helper.getOrInitBalance(walletBalanceRepository, saved.getId());
        balance.setAvailable(balance.getAvailable().add(amount));
        balance.setLastUpdated(LocalDateTime.now());
        walletBalanceRepository.save(balance);
    }

    @Transactional
    public WalletBalanceResponse lockBalance(Long walletId, BigDecimal amount, String reason) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Lock amount must be greater than zero");
        }
        WalletEntity wallet = requireActiveWallet(walletId);
        WalletBalanceEntity balance = helper.getOrInitBalance(walletBalanceRepository, walletId);
        if (balance.getAvailable().compareTo(amount) < 0) {
            throw new InsufficientBalanceException("Insufficient available balance to lock: requested="
                    + amount + ", available=" + balance.getAvailable());
        }

        LocalDateTime now = LocalDateTime.now();
        balance.setAvailable(balance.getAvailable().subtract(amount));
        balance.setLocked(balance.getLocked().add(amount));
        persistSyncedBalances(wallet, balance, now);
        saveTransaction(wallet, TransactionType.FEE, amount, BigDecimal.ZERO, null, null,
                "LOCK: " + (reason != null ? reason : "Funds locked"), null, now);
        return toBalanceResponse(wallet, balance);
    }

    @Transactional
    public WalletBalanceResponse unlockBalance(Long walletId, BigDecimal amount, String reason) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Unlock amount must be greater than zero");
        }
        WalletEntity wallet = requireActiveWallet(walletId);
        WalletBalanceEntity balance = helper.getOrInitBalance(walletBalanceRepository, walletId);
        if (balance.getLocked().compareTo(amount) < 0) {
            throw new BusinessException("Insufficient locked balance to unlock: requested="
                    + amount + ", locked=" + balance.getLocked());
        }

        LocalDateTime now = LocalDateTime.now();
        balance.setLocked(balance.getLocked().subtract(amount));
        balance.setAvailable(balance.getAvailable().add(amount));
        persistSyncedBalances(wallet, balance, now);
        saveTransaction(wallet, TransactionType.REFUND, amount, BigDecimal.ZERO, null, null,
                "UNLOCK: " + (reason != null ? reason : "Funds unlocked"), null, now);
        return toBalanceResponse(wallet, balance);
    }

    @Transactional
    public WalletTransferResponse transfer(WalletTransferRequest request) {
        if (request.getFromWalletId().equals(request.getToWalletId())) {
            throw new BusinessException("Cannot transfer to the same wallet");
        }
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Transfer amount must be greater than zero");
        }
        WalletEntity fromWallet = walletRepository.findById(request.getFromWalletId())
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", "fromWalletId", request.getFromWalletId()));
        if (fromWallet.getStatus() != WalletStatus.ACTIVE) {
            throw new BusinessException("Source wallet is not active");
        }
        WalletEntity toWallet = walletRepository.findById(request.getToWalletId())
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", "toWalletId", request.getToWalletId()));
        if (toWallet.getStatus() != WalletStatus.ACTIVE) {
            throw new BusinessException("Destination wallet is not active");
        }
        if (!fromWallet.getCurrency().equalsIgnoreCase(toWallet.getCurrency())) {
            throw new BusinessException("Currencies must match for internal transfer: source="
                    + fromWallet.getCurrency() + ", dest=" + toWallet.getCurrency());
        }

        WalletBalanceEntity fromBal = helper.getOrInitBalance(walletBalanceRepository, fromWallet.getId());
        if (fromBal.getAvailable().compareTo(request.getAmount()) < 0) {
            throw new InsufficientBalanceException("Insufficient available balance for transfer: available="
                    + fromBal.getAvailable() + ", requested=" + request.getAmount());
        }
        WalletBalanceEntity toBal = helper.getOrInitBalance(walletBalanceRepository, toWallet.getId());
        LocalDateTime now = LocalDateTime.now();

        fromBal.setAvailable(fromBal.getAvailable().subtract(request.getAmount()));
        toBal.setAvailable(toBal.getAvailable().add(request.getAmount()));
        persistSyncedBalances(fromWallet, fromBal, now);
        persistSyncedBalances(toWallet, toBal, now);

        String transferUuid = UUID.randomUUID().toString();
        String suffix = request.getDescription() != null ? ": " + request.getDescription() : "";
        saveTransaction(fromWallet, TransactionType.TRANSFER_OUT, request.getAmount().negate(), BigDecimal.ZERO,
                transferUuid, "INTERNAL_TRANSFER", "Transfer to wallet " + toWallet.getUuid() + suffix, null, now);
        saveTransaction(toWallet, TransactionType.TRANSFER_IN, request.getAmount(), BigDecimal.ZERO,
                transferUuid, "INTERNAL_TRANSFER", "Transfer from wallet " + fromWallet.getUuid() + suffix, null, now);

        return WalletTransferResponse.builder()
                .transferUuid(transferUuid)
                .fromWalletId(fromWallet.getId())
                .toWalletId(toWallet.getId())
                .amount(request.getAmount())
                .currency(fromWallet.getCurrency())
                .status(TransactionStatus.COMPLETED)
                .description(request.getDescription())
                .timestamp(now)
                .build();
    }

    @Transactional(readOnly = true)
    public List<WalletTransactionResponse> getWalletTransactions(Long walletId) {
        walletRepository.findById(walletId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", "id", walletId));
        return walletTransactionRepository.findByWalletIdOrderByCreatedAtDesc(walletId).stream()
                .map(tx -> WalletTransactionResponse.builder()
                        .id(tx.getId())
                        .uuid(tx.getUuid())
                        .walletId(tx.getWalletId())
                        .userId(tx.getUserId())
                        .transactionType(tx.getTransactionType())
                        .amount(tx.getAmount())
                        .fee(tx.getFee())
                        .currency(tx.getCurrency())
                        .status(tx.getStatus())
                        .referenceId(tx.getReferenceId())
                        .description(tx.getDescription())
                        .createdAt(tx.getCreatedAt())
                        .build())
                .toList();
    }

    private WalletEntity requireActiveWallet(Long walletId) {
        WalletEntity wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", "id", walletId));
        if (wallet.getStatus() != WalletStatus.ACTIVE) {
            throw new BusinessException("Wallet is not active");
        }
        return wallet;
    }

    private void persistSyncedBalances(WalletEntity wallet, WalletBalanceEntity balance, LocalDateTime now) {
        balance.setLastUpdated(now);
        walletBalanceRepository.save(balance);
        wallet.setBalance(balance.getAvailable());
        wallet.setLockedBalance(balance.getLocked());
        wallet.setUpdatedAt(now);
        walletRepository.save(wallet);
    }

    private void saveTransaction(
            WalletEntity wallet,
            TransactionType type,
            BigDecimal amount,
            BigDecimal fee,
            String referenceId,
            String referenceType,
            String description,
            String metadata,
            LocalDateTime now
    ) {
        walletTransactionRepository.save(WalletTransactionEntity.builder()
                .uuid(UUID.randomUUID().toString())
                .walletId(wallet.getId())
                .userId(wallet.getUserId())
                .transactionType(type)
                .amount(amount)
                .fee(fee)
                .currency(wallet.getCurrency())
                .status(TransactionStatus.COMPLETED)
                .referenceId(referenceId)
                .referenceType(referenceType)
                .description(description)
                .metadata(metadata)
                .createdAt(now)
                .completedAt(now)
                .build());
    }

    static WalletBalanceResponse toBalanceResponse(WalletEntity wallet, WalletBalanceEntity balance) {
        return WalletBalanceResponse.builder()
                .walletId(wallet.getId())
                .uuid(wallet.getUuid())
                .userId(wallet.getUserId())
                .walletType(wallet.getWalletType())
                .currency(wallet.getCurrency())
                .available(balance.getAvailable())
                .locked(balance.getLocked())
                .total(balance.getTotal())
                .lastUpdated(balance.getLastUpdated())
                .build();
    }
}
