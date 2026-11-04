package org.oenexa.wallet.service;

import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.exception.DuplicateResourceException;
import org.oenexa.common.exception.InsufficientBalanceException;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.wallet.dto.*;
import org.oenexa.wallet.entity.WalletBalanceEntity;
import org.oenexa.wallet.entity.WalletEntity;
import org.oenexa.wallet.entity.WalletEntity.WalletStatus;
import org.oenexa.wallet.entity.WalletEntity.WalletType;
import org.oenexa.wallet.entity.WalletTransactionEntity;
import org.oenexa.wallet.entity.WalletTransactionEntity.TransactionStatus;
import org.oenexa.wallet.entity.WalletTransactionEntity.TransactionType;
import org.oenexa.wallet.repository.WalletBalanceRepository;
import org.oenexa.wallet.repository.WalletRepository;
import org.oenexa.wallet.repository.WalletTransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
public class WalletService {
    private final WalletRepository walletRepository;
    private final WalletBalanceRepository walletBalanceRepository;
    private final WalletTransactionRepository walletTransactionRepository;

    public WalletService(WalletRepository walletRepository,
                         WalletBalanceRepository walletBalanceRepository,
                         WalletTransactionRepository walletTransactionRepository) {
        this.walletRepository = walletRepository;
        this.walletBalanceRepository = walletBalanceRepository;
        this.walletTransactionRepository = walletTransactionRepository;
    }

    public List<WalletEntity> getWallets(Long userId) {
        return walletRepository.findByUserId(userId);
    }

    @Transactional
    public WalletResponse createWallet(CreateWalletRequest request) {
        String currency = request.getCurrency().trim().toUpperCase();
        
        walletRepository.findByUserIdAndWalletTypeAndCurrency(request.getUserId(), request.getWalletType(), currency)
                .ifPresent(existing -> {
                    throw new DuplicateResourceException(
                            "Wallet already exists for user " + request.getUserId() +
                                    " with type " + request.getWalletType() +
                                    " and currency " + currency);
                });

        LocalDateTime now = LocalDateTime.now();
        WalletEntity wallet = WalletEntity.builder()
                .uuid(UUID.randomUUID().toString())
                .userId(request.getUserId())
                .walletType(request.getWalletType())
                .currency(currency)
                .status(WalletStatus.ACTIVE)
                .isDefault(Boolean.TRUE.equals(request.getIsDefault()))
                .balance(BigDecimal.ZERO)
                .lockedBalance(BigDecimal.ZERO)
                .createdAt(now)
                .updatedAt(now)
                .build();

        WalletEntity savedWallet = walletRepository.save(wallet);

        WalletBalanceEntity balance = WalletBalanceEntity.builder()
                .walletId(savedWallet.getId())
                .available(BigDecimal.ZERO)
                .locked(BigDecimal.ZERO)
                .lastUpdated(now)
                .build();

        WalletBalanceEntity savedBalance = walletBalanceRepository.save(balance);

        return toResponse(savedWallet, savedBalance);
    }

    @Transactional(readOnly = true)
    public WalletResponse getWalletById(Long id) {
        WalletEntity wallet = walletRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", "id", id));
        WalletBalanceEntity balance = getOrInitBalance(wallet.getId());
        return toResponse(wallet, balance);
    }

    @Transactional(readOnly = true)
    public WalletResponse getWalletByUuid(String uuid) {
        WalletEntity wallet = walletRepository.findByUuid(uuid)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", "uuid", uuid));
        WalletBalanceEntity balance = getOrInitBalance(wallet.getId());
        return toResponse(wallet, balance);
    }

    @Transactional(readOnly = true)
    public List<WalletResponse> getUserWallets(Long userId, WalletType walletType) {
        List<WalletEntity> wallets;
        if (walletType != null) {
            wallets = walletRepository.findByUserIdAndWalletType(userId, walletType);
        } else {
            wallets = walletRepository.findByUserId(userId);
        }

        return wallets.stream()
                .map(w -> toResponse(w, getOrInitBalance(w.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public WalletBalanceResponse getWalletBalance(Long walletId) {
        WalletEntity wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", "id", walletId));
        WalletBalanceEntity balance = getOrInitBalance(walletId);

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

    @Transactional
    public WalletResponse updateWalletStatus(Long walletId, WalletStatus status) {
        WalletEntity wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", "id", walletId));

        wallet.setStatus(status);
        wallet.setUpdatedAt(LocalDateTime.now());
        WalletEntity updatedWallet = walletRepository.save(wallet);

        WalletBalanceEntity balance = getOrInitBalance(walletId);
        return toResponse(updatedWallet, balance);
    }

    @Transactional
    public void addBalance(Long userId, String currency, BigDecimal amount) {
        String curr = currency.trim().toUpperCase();
        WalletEntity wallet = walletRepository.findByUserIdAndCurrency(userId, curr)
                .orElseGet(() -> {
                    LocalDateTime now = LocalDateTime.now();
                    WalletEntity w = new WalletEntity();
                    w.setUuid(UUID.randomUUID().toString());
                    w.setUserId(userId);
                    w.setCurrency(curr);
                    w.setWalletType(WalletType.SPOT);
                    w.setStatus(WalletStatus.ACTIVE);
                    w.setIsDefault(true);
                    w.setBalance(BigDecimal.ZERO);
                    w.setLockedBalance(BigDecimal.ZERO);
                    w.setCreatedAt(now);
                    w.setUpdatedAt(now);
                    return w;
                });

        wallet.setBalance(wallet.getBalance().add(amount));
        wallet.setUpdatedAt(LocalDateTime.now());
        WalletEntity saved = walletRepository.save(wallet);

        WalletBalanceEntity balance = getOrInitBalance(saved.getId());
        balance.setAvailable(balance.getAvailable().add(amount));
        balance.setLastUpdated(LocalDateTime.now());
        walletBalanceRepository.save(balance);
    }

    @Transactional
    public WalletBalanceResponse lockBalance(Long walletId, BigDecimal amount, String reason) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Lock amount must be greater than zero");
        }

        WalletEntity wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", "id", walletId));

        if (wallet.getStatus() != WalletStatus.ACTIVE) {
            throw new BusinessException("Wallet is not active");
        }

        WalletBalanceEntity balance = getOrInitBalance(walletId);
        if (balance.getAvailable().compareTo(amount) < 0) {
            throw new InsufficientBalanceException("Insufficient available balance to lock: requested=" + amount + ", available=" + balance.getAvailable());
        }

        LocalDateTime now = LocalDateTime.now();
        balance.setAvailable(balance.getAvailable().subtract(amount));
        balance.setLocked(balance.getLocked().add(amount));
        balance.setLastUpdated(now);
        walletBalanceRepository.save(balance);

        wallet.setBalance(balance.getAvailable());
        wallet.setLockedBalance(balance.getLocked());
        wallet.setUpdatedAt(now);
        walletRepository.save(wallet);

        WalletTransactionEntity tx = WalletTransactionEntity.builder()
                .uuid(UUID.randomUUID().toString())
                .walletId(wallet.getId())
                .userId(wallet.getUserId())
                .transactionType(TransactionType.FEE)
                .amount(amount)
                .fee(BigDecimal.ZERO)
                .currency(wallet.getCurrency())
                .status(TransactionStatus.COMPLETED)
                .description("LOCK: " + (reason != null ? reason : "Funds locked"))
                .createdAt(now)
                .completedAt(now)
                .build();
        walletTransactionRepository.save(tx);

        return getWalletBalance(walletId);
    }

    @Transactional
    public WalletBalanceResponse unlockBalance(Long walletId, BigDecimal amount, String reason) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Unlock amount must be greater than zero");
        }

        WalletEntity wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", "id", walletId));

        if (wallet.getStatus() != WalletStatus.ACTIVE) {
            throw new BusinessException("Wallet is not active");
        }

        WalletBalanceEntity balance = getOrInitBalance(walletId);
        if (balance.getLocked().compareTo(amount) < 0) {
            throw new BusinessException("Insufficient locked balance to unlock: requested=" + amount + ", locked=" + balance.getLocked());
        }

        LocalDateTime now = LocalDateTime.now();
        balance.setLocked(balance.getLocked().subtract(amount));
        balance.setAvailable(balance.getAvailable().add(amount));
        balance.setLastUpdated(now);
        walletBalanceRepository.save(balance);

        wallet.setBalance(balance.getAvailable());
        wallet.setLockedBalance(balance.getLocked());
        wallet.setUpdatedAt(now);
        walletRepository.save(wallet);

        WalletTransactionEntity tx = WalletTransactionEntity.builder()
                .uuid(UUID.randomUUID().toString())
                .walletId(wallet.getId())
                .userId(wallet.getUserId())
                .transactionType(TransactionType.REFUND)
                .amount(amount)
                .fee(BigDecimal.ZERO)
                .currency(wallet.getCurrency())
                .status(TransactionStatus.COMPLETED)
                .description("UNLOCK: " + (reason != null ? reason : "Funds unlocked"))
                .createdAt(now)
                .completedAt(now)
                .build();
        walletTransactionRepository.save(tx);

        return getWalletBalance(walletId);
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
            throw new BusinessException("Currencies must match for internal transfer: source=" +
                    fromWallet.getCurrency() + ", dest=" + toWallet.getCurrency());
        }

        WalletBalanceEntity fromBal = getOrInitBalance(fromWallet.getId());
        if (fromBal.getAvailable().compareTo(request.getAmount()) < 0) {
            throw new InsufficientBalanceException("Insufficient available balance for transfer: available=" +
                    fromBal.getAvailable() + ", requested=" + request.getAmount());
        }

        WalletBalanceEntity toBal = getOrInitBalance(toWallet.getId());
        LocalDateTime now = LocalDateTime.now();

        // Double-entry ledger balance updates
        fromBal.setAvailable(fromBal.getAvailable().subtract(request.getAmount()));
        fromBal.setLastUpdated(now);
        fromWallet.setBalance(fromBal.getAvailable());
        fromWallet.setUpdatedAt(now);

        toBal.setAvailable(toBal.getAvailable().add(request.getAmount()));
        toBal.setLastUpdated(now);
        toWallet.setBalance(toBal.getAvailable());
        toWallet.setUpdatedAt(now);

        walletRepository.save(fromWallet);
        walletBalanceRepository.save(fromBal);
        walletRepository.save(toWallet);
        walletBalanceRepository.save(toBal);

        String transferUuid = UUID.randomUUID().toString();

        // Double-entry record 1: Debit from source wallet
        WalletTransactionEntity debitTx = WalletTransactionEntity.builder()
                .uuid(UUID.randomUUID().toString())
                .walletId(fromWallet.getId())
                .userId(fromWallet.getUserId())
                .transactionType(TransactionType.TRANSFER_OUT)
                .amount(request.getAmount().negate())
                .fee(BigDecimal.ZERO)
                .currency(fromWallet.getCurrency())
                .status(TransactionStatus.COMPLETED)
                .referenceId(transferUuid)
                .referenceType("INTERNAL_TRANSFER")
                .description("Transfer to wallet " + toWallet.getUuid() + (request.getDescription() != null ? ": " + request.getDescription() : ""))
                .createdAt(now)
                .completedAt(now)
                .build();
        walletTransactionRepository.save(debitTx);

        // Double-entry record 2: Credit to destination wallet
        WalletTransactionEntity creditTx = WalletTransactionEntity.builder()
                .uuid(UUID.randomUUID().toString())
                .walletId(toWallet.getId())
                .userId(toWallet.getUserId())
                .transactionType(TransactionType.TRANSFER_IN)
                .amount(request.getAmount())
                .fee(BigDecimal.ZERO)
                .currency(toWallet.getCurrency())
                .status(TransactionStatus.COMPLETED)
                .referenceId(transferUuid)
                .referenceType("INTERNAL_TRANSFER")
                .description("Transfer from wallet " + fromWallet.getUuid() + (request.getDescription() != null ? ": " + request.getDescription() : ""))
                .createdAt(now)
                .completedAt(now)
                .build();
        walletTransactionRepository.save(creditTx);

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

    private WalletBalanceEntity getOrInitBalance(Long walletId) {
        return walletBalanceRepository.findByWalletId(walletId)
                .orElseGet(() -> {
                    WalletBalanceEntity newBal = WalletBalanceEntity.builder()
                            .walletId(walletId)
                            .available(BigDecimal.ZERO)
                            .locked(BigDecimal.ZERO)
                            .lastUpdated(LocalDateTime.now())
                            .build();
                    return walletBalanceRepository.save(newBal);
                });
    }

    private WalletResponse toResponse(WalletEntity wallet, WalletBalanceEntity balance) {
        return WalletResponse.builder()
                .id(wallet.getId())
                .uuid(wallet.getUuid())
                .userId(wallet.getUserId())
                .walletType(wallet.getWalletType())
                .currency(wallet.getCurrency())
                .balance(balance.getAvailable())
                .lockedBalance(balance.getLocked())
                .totalBalance(balance.getTotal())
                .status(wallet.getStatus())
                .isDefault(wallet.getIsDefault())
                .createdAt(wallet.getCreatedAt())
                .updatedAt(wallet.getUpdatedAt())
                .build();
    }
}
