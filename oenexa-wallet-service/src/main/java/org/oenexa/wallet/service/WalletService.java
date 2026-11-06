package org.oenexa.wallet.service;

import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.exception.DuplicateResourceException;
import org.oenexa.common.exception.InsufficientBalanceException;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.wallet.dto.*;
import org.oenexa.wallet.entity.WalletAddressEntity;
import org.oenexa.wallet.entity.WalletAddressEntity.AddressStatus;
import org.oenexa.wallet.entity.WalletBalanceEntity;
import org.oenexa.wallet.entity.WalletEntity;
import org.oenexa.wallet.entity.WalletEntity.WalletStatus;
import org.oenexa.wallet.entity.WalletEntity.WalletType;
import org.oenexa.wallet.entity.WalletTransactionEntity;
import org.oenexa.wallet.entity.WalletTransactionEntity.TransactionStatus;
import org.oenexa.wallet.entity.WalletTransactionEntity.TransactionType;
import org.oenexa.wallet.kafka.WalletEventPublisher;
import org.oenexa.wallet.repository.WalletAddressRepository;
import org.oenexa.wallet.repository.WalletBalanceRepository;
import org.oenexa.wallet.repository.WalletRepository;
import org.oenexa.wallet.repository.WalletTransactionRepository;
import org.oenexa.wallet.util.CryptoAddressGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class WalletService {
    private final WalletRepository walletRepository;
    private final WalletBalanceRepository walletBalanceRepository;
    private final WalletTransactionRepository walletTransactionRepository;
    private final WalletAddressRepository walletAddressRepository;
    private final WalletEventPublisher walletEventPublisher;

    public WalletService(WalletRepository walletRepository,
                         WalletBalanceRepository walletBalanceRepository,
                         WalletTransactionRepository walletTransactionRepository) {
        this(walletRepository, walletBalanceRepository, walletTransactionRepository, null, null);
    }

    public WalletService(WalletRepository walletRepository,
                         WalletBalanceRepository walletBalanceRepository,
                         WalletTransactionRepository walletTransactionRepository,
                         WalletAddressRepository walletAddressRepository) {
        this(walletRepository, walletBalanceRepository, walletTransactionRepository, walletAddressRepository, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public WalletService(WalletRepository walletRepository,
                         WalletBalanceRepository walletBalanceRepository,
                         WalletTransactionRepository walletTransactionRepository,
                         WalletAddressRepository walletAddressRepository,
                         @org.springframework.beans.factory.annotation.Autowired(required = false) WalletEventPublisher walletEventPublisher) {
        this.walletRepository = walletRepository;
        this.walletBalanceRepository = walletBalanceRepository;
        this.walletTransactionRepository = walletTransactionRepository;
        this.walletAddressRepository = walletAddressRepository;
        this.walletEventPublisher = walletEventPublisher;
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

    // =========================================================================
    // MULTI-COIN DEPOSIT & ADDRESS PROVISIONING
    // =========================================================================

    @Transactional
    public WalletAddressResponse generateDepositAddress(GenerateDepositAddressRequest request) {
        if (request.userId() == null) {
            throw new BusinessException("User ID is required to generate deposit address");
        }
        if (request.currency() == null || request.currency().isBlank()) {
            throw new BusinessException("Currency is required");
        }
        if (request.blockchain() == null || request.blockchain().isBlank()) {
            throw new BusinessException("Blockchain network is required");
        }

        String curr = request.currency().trim().toUpperCase();
        String chain = request.blockchain().trim().toUpperCase();

        // 1. Get or create spot wallet for this currency
        WalletEntity wallet = walletRepository.findByUserIdAndCurrency(request.userId(), curr)
                .orElseGet(() -> {
                    LocalDateTime now = LocalDateTime.now();
                    WalletEntity w = WalletEntity.builder()
                            .uuid(UUID.randomUUID().toString())
                            .userId(request.userId())
                            .walletType(WalletType.SPOT)
                            .currency(curr)
                            .status(WalletStatus.ACTIVE)
                            .isDefault(true)
                            .balance(BigDecimal.ZERO)
                            .lockedBalance(BigDecimal.ZERO)
                            .createdAt(now)
                            .updatedAt(now)
                            .build();
                    WalletEntity saved = walletRepository.save(w);
                    getOrInitBalance(saved.getId());
                    return saved;
                });

        // 2. Check if address already exists
        if (walletAddressRepository != null) {
            var existing = walletAddressRepository.findByUserIdAndCurrencyAndBlockchain(request.userId(), curr, chain);
            if (existing.isPresent()) {
                return toAddressResponse(existing.get());
            }
        }

        // 3. Generate new address
        String address = CryptoAddressGenerator.generateAddress(request.userId(), curr, chain);
        String tag = CryptoAddressGenerator.generateAddressTag(request.userId(), chain);
        String label = (request.label() != null && !request.label().isBlank())
                ? request.label().trim()
                : curr + " " + chain + " Deposit Address";

        WalletAddressEntity entity = WalletAddressEntity.builder()
                .walletId(wallet.getId())
                .userId(request.userId())
                .currency(curr)
                .blockchain(chain)
                .address(address)
                .addressTag(tag)
                .isInternal(false)
                .label(label)
                .status(AddressStatus.ACTIVE)
                .createdAt(LocalDateTime.now())
                .build();

        if (walletAddressRepository != null) {
            entity = walletAddressRepository.save(entity);
        }

        WalletAddressResponse response = toAddressResponse(entity);
        if (walletEventPublisher != null) {
            walletEventPublisher.publishWalletEvent(
                    EventTopics.WALLET_ADDRESS_GENERATED,
                    PlatformEvent.create("oenexa-wallet-service", String.valueOf(request.userId()),
                            UUID.randomUUID().toString(), EventTopics.WALLET_ADDRESS_GENERATED, response)
            );
        }

        return response;
    }

    @Transactional(readOnly = true)
    public List<WalletAddressResponse> getDepositAddresses(Long userId, String currency) {
        if (userId == null) {
            throw new BusinessException("User ID is required");
        }
        if (walletAddressRepository == null) {
            return List.of();
        }

        List<WalletAddressEntity> list;
        if (currency != null && !currency.isBlank()) {
            list = walletAddressRepository.findByUserIdAndCurrency(userId, currency.trim().toUpperCase());
        } else {
            list = walletAddressRepository.findByUserId(userId);
        }

        return list.stream().map(this::toAddressResponse).toList();
    }

    @Transactional
    public DepositFundsResponse depositFunds(DepositFundsRequest request) {
        if (request.userId() == null) {
            throw new BusinessException("User ID is required");
        }
        if (request.currency() == null || request.currency().isBlank()) {
            throw new BusinessException("Currency is required");
        }
        if (request.blockchain() == null || request.blockchain().isBlank()) {
            throw new BusinessException("Blockchain network is required");
        }
        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Deposit amount must be strictly greater than zero");
        }

        String curr = request.currency().trim().toUpperCase();
        String chain = request.blockchain().trim().toUpperCase();
        BigDecimal amount = request.amount();

        // Minimum deposit threshold enforcement
        BigDecimal minDeposit = getMinimumDeposit(curr);
        if (amount.compareTo(minDeposit) < 0) {
            throw new BusinessException("Deposit amount " + amount + " " + curr +
                    " is below the minimum required threshold of " + minDeposit + " " + curr);
        }

        // Idempotency & Replay Protection
        String txHash = (request.txHash() != null && !request.txHash().isBlank())
                ? request.txHash().trim()
                : "0x" + UUID.randomUUID().toString().replace("-", "");

        boolean alreadyProcessed = walletTransactionRepository.findAll().stream()
                .anyMatch(tx -> txHash.equalsIgnoreCase(tx.getReferenceId()));
        if (alreadyProcessed) {
            throw new DuplicateResourceException("Deposit transaction with hash " + txHash + " has already been credited");
        }

        LocalDateTime now = LocalDateTime.now();

        // 1. Get or create wallet
        WalletEntity wallet = walletRepository.findByUserIdAndCurrency(request.userId(), curr)
                .orElseGet(() -> {
                    WalletEntity w = WalletEntity.builder()
                            .uuid(UUID.randomUUID().toString())
                            .userId(request.userId())
                            .walletType(WalletType.SPOT)
                            .currency(curr)
                            .status(WalletStatus.ACTIVE)
                            .isDefault(true)
                            .balance(BigDecimal.ZERO)
                            .lockedBalance(BigDecimal.ZERO)
                            .createdAt(now)
                            .updatedAt(now)
                            .build();
                    return walletRepository.save(w);
                });

        if (wallet.getStatus() != WalletStatus.ACTIVE) {
            throw new BusinessException("Target wallet for currency " + curr + " is not active");
        }

        // 2. Ensure deposit address is recorded
        if (walletAddressRepository != null) {
            walletAddressRepository.findByUserIdAndCurrencyAndBlockchain(request.userId(), curr, chain)
                    .orElseGet(() -> {
                        String addr = (request.toAddress() != null && !request.toAddress().isBlank())
                                ? request.toAddress().trim()
                                : CryptoAddressGenerator.generateAddress(request.userId(), curr, chain);
                        String tag = CryptoAddressGenerator.generateAddressTag(request.userId(), chain);
                        WalletAddressEntity newAddr = WalletAddressEntity.builder()
                                .walletId(wallet.getId())
                                .userId(request.userId())
                                .currency(curr)
                                .blockchain(chain)
                                .address(addr)
                                .addressTag(tag)
                                .isInternal(false)
                                .label(curr + " " + chain + " Deposit Address")
                                .status(AddressStatus.ACTIVE)
                                .createdAt(now)
                                .build();
                        return walletAddressRepository.save(newAddr);
                    });
        }

        // 3. Double-entry ledger balance updates
        WalletBalanceEntity balance = getOrInitBalance(wallet.getId());
        balance.setAvailable(balance.getAvailable().add(amount));
        balance.setLastUpdated(now);
        walletBalanceRepository.save(balance);

        wallet.setBalance(balance.getAvailable());
        wallet.setUpdatedAt(now);
        walletRepository.save(wallet);

        // 4. Create immutable deposit transaction record
        String depositId = "DEP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String desc = (request.description() != null && !request.description().isBlank())
                ? request.description().trim()
                : "Blockchain deposit of " + amount + " " + curr + " via " + chain;

        String metaJson = String.format("{\"network\":\"%s\",\"confirmations\":12,\"fromAddress\":\"%s\",\"toAddress\":\"%s\"}",
                chain,
                request.fromAddress() != null ? request.fromAddress().trim() : "external_network",
                request.toAddress() != null ? request.toAddress().trim() : "oenexa_vault");

        WalletTransactionEntity tx = WalletTransactionEntity.builder()
                .uuid(UUID.randomUUID().toString())
                .walletId(wallet.getId())
                .userId(request.userId())
                .transactionType(TransactionType.DEPOSIT)
                .amount(amount)
                .fee(BigDecimal.ZERO)
                .currency(curr)
                .status(TransactionStatus.COMPLETED)
                .referenceId(txHash)
                .referenceType("BLOCKCHAIN_DEPOSIT")
                .description(desc)
                .metadata(metaJson)
                .createdAt(now)
                .completedAt(now)
                .build();
        walletTransactionRepository.save(tx);

        DepositFundsResponse response = new DepositFundsResponse(
                depositId,
                wallet.getId(),
                request.userId(),
                curr,
                chain,
                amount,
                txHash,
                TransactionStatus.COMPLETED,
                balance.getAvailable(),
                balance.getTotal(),
                now
        );

        if (walletEventPublisher != null) {
            walletEventPublisher.publishWalletEvent(
                    EventTopics.WALLET_DEPOSIT_COMPLETED,
                    PlatformEvent.create("oenexa-wallet-service", String.valueOf(request.userId()),
                            txHash, EventTopics.WALLET_DEPOSIT_COMPLETED, response)
            );
        }

        return response;
    }

    @Transactional(readOnly = true)
    public PortfolioSummaryResponse getPortfolioSummary(Long userId) {
        if (userId == null) {
            throw new BusinessException("User ID is required");
        }

        List<WalletEntity> userWallets = walletRepository.findByUserId(userId);
        if (userWallets.isEmpty()) {
            return new PortfolioSummaryResponse(
                    userId, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, List.of(), LocalDateTime.now()
            );
        }

        BigDecimal totalEquityUsd = BigDecimal.ZERO;
        BigDecimal totalAvailableUsd = BigDecimal.ZERO;
        BigDecimal totalLockedUsd = BigDecimal.ZERO;

        List<PortfolioAssetSummaryDto> assetSummaries = new ArrayList<>();

        for (WalletEntity wallet : userWallets) {
            WalletBalanceEntity bal = getOrInitBalance(wallet.getId());
            BigDecimal price = getReferenceUsdPrice(wallet.getCurrency());
            BigDecimal availUsd = bal.getAvailable().multiply(price);
            BigDecimal lockedUsd = bal.getLocked().multiply(price);
            BigDecimal totalUsd = bal.getTotal().multiply(price);

            totalEquityUsd = totalEquityUsd.add(totalUsd);
            totalAvailableUsd = totalAvailableUsd.add(availUsd);
            totalLockedUsd = totalLockedUsd.add(lockedUsd);

            assetSummaries.add(new PortfolioAssetSummaryDto(
                    wallet.getCurrency(),
                    bal.getAvailable(),
                    bal.getLocked(),
                    bal.getTotal(),
                    price,
                    totalUsd,
                    BigDecimal.ZERO
            ));
        }

        final BigDecimal finalTotalEquity = totalEquityUsd;
        List<PortfolioAssetSummaryDto> calculatedAssets = assetSummaries.stream()
                .map(a -> {
                    BigDecimal pct = BigDecimal.ZERO;
                    if (finalTotalEquity.compareTo(BigDecimal.ZERO) > 0) {
                        pct = a.usdValue().multiply(new BigDecimal("100"))
                                .divide(finalTotalEquity, 2, RoundingMode.HALF_UP);
                    }
                    return new PortfolioAssetSummaryDto(
                            a.currency(), a.available(), a.locked(), a.total(), a.usdPrice(), a.usdValue(), pct
                    );
                })
                .toList();

        return new PortfolioSummaryResponse(
                userId, totalEquityUsd, totalAvailableUsd, totalLockedUsd, calculatedAssets, LocalDateTime.now()
        );
    }

    private BigDecimal getMinimumDeposit(String currency) {
        return switch (currency) {
            case "USDT", "USDC", "USD" -> new BigDecimal("10.00");
            case "BTC" -> new BigDecimal("0.0001");
            case "ETH" -> new BigDecimal("0.005");
            case "SOL" -> new BigDecimal("0.05");
            case "BNB" -> new BigDecimal("0.01");
            default -> new BigDecimal("0.0001");
        };
    }

    private BigDecimal getReferenceUsdPrice(String currency) {
        return switch (currency.toUpperCase()) {
            case "USDT", "USD", "USDC" -> BigDecimal.ONE;
            case "BTC" -> new BigDecimal("68500.00");
            case "ETH" -> new BigDecimal("3550.00");
            case "SOL" -> new BigDecimal("185.00");
            case "BNB" -> new BigDecimal("595.00");
            default -> BigDecimal.ONE;
        };
    }

    private WalletAddressResponse toAddressResponse(WalletAddressEntity e) {
        return new WalletAddressResponse(
                e.getId(),
                e.getWalletId(),
                e.getUserId(),
                e.getCurrency(),
                e.getBlockchain(),
                e.getAddress(),
                e.getAddressTag(),
                e.getLabel(),
                e.getStatus(),
                e.getCreatedAt()
        );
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

    @Transactional
    public WithdrawFundsResponse withdrawFunds(WithdrawFundsRequest request) {
        if (request == null) {
            throw new BusinessException("Withdrawal request cannot be null");
        }
        if (request.userId() == null) {
            throw new BusinessException("User ID is required");
        }
        if (request.currency() == null || request.currency().isBlank()) {
            throw new BusinessException("Currency is required");
        }
        if (request.blockchain() == null || request.blockchain().isBlank()) {
            throw new BusinessException("Blockchain network is required");
        }
        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Amount must be greater than zero");
        }
        if (request.destinationAddress() == null || request.destinationAddress().isBlank()) {
            throw new BusinessException("Destination address is required");
        }

        String curr = request.currency().trim().toUpperCase();
        String chain = request.blockchain().trim().toUpperCase();
        String destAddress = request.destinationAddress().trim();

        // 1. Destination address validation
        if (!CryptoAddressGenerator.isValidAddress(destAddress, chain)) {
            throw new BusinessException("Invalid destination address '" + destAddress + "' for blockchain " + chain);
        }

        // 2. Fee & minimum withdrawal validation
        NetworkFeeDto feeSchedule = resolveFeeSchedule(curr, chain);
        BigDecimal minWithdrawal = feeSchedule.minWithdrawal();
        BigDecimal networkFee = feeSchedule.fee();

        if (request.amount().compareTo(minWithdrawal) < 0) {
            throw new BusinessException(String.format("Withdrawal amount %s is below minimum required %s for %s on %s",
                    request.amount(), minWithdrawal, curr, chain));
        }

        if (request.amount().compareTo(networkFee) <= 0) {
            throw new BusinessException("Withdrawal amount " + request.amount() +
                    " must be strictly greater than network fee " + networkFee);
        }

        BigDecimal netAmount = request.amount().subtract(networkFee);

        // 3. Locate active SPOT wallet
        WalletEntity wallet = walletRepository.findByUserIdAndWalletTypeAndCurrency(
                request.userId(), WalletType.SPOT, curr)
                .or(() -> walletRepository.findByUserIdAndCurrency(request.userId(), curr))
                .orElseThrow(() -> new ResourceNotFoundException("Active wallet not found for user " +
                        request.userId() + " and currency " + curr));

        if (wallet.getStatus() != WalletStatus.ACTIVE) {
            throw new BusinessException("Wallet is not active (status: " + wallet.getStatus() + ")");
        }

        // 4. Double-entry ledger balance check & debit
        WalletBalanceEntity balance = getOrInitBalance(wallet.getId());
        if (balance.getAvailable().compareTo(request.amount()) < 0) {
            throw new InsufficientBalanceException("Insufficient available balance. Required: " +
                    request.amount() + ", Available: " + balance.getAvailable());
        }

        LocalDateTime now = LocalDateTime.now();
        balance.setAvailable(balance.getAvailable().subtract(request.amount()));
        balance.setLastUpdated(now);
        walletBalanceRepository.save(balance);

        wallet.setBalance(balance.getAvailable());
        wallet.setUpdatedAt(now);
        walletRepository.save(wallet);

        // 5. Generate cryptographic txHash & create immutable transaction record
        String txHash = CryptoAddressGenerator.generateTxHash("0x");
        String withdrawalId = "WTH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String desc = (request.description() != null && !request.description().isBlank())
                ? request.description().trim()
                : "Blockchain withdrawal of " + request.amount() + " " + curr + " (Net: " + netAmount + ") to " + destAddress;

        String metaJson = String.format("{\"network\":\"%s\",\"fee\":%s,\"netAmount\":%s,\"toAddress\":\"%s\",\"tag\":\"%s\"}",
                chain, networkFee.toPlainString(), netAmount.toPlainString(), destAddress,
                request.addressTag() != null ? request.addressTag().trim() : "");

        WalletTransactionEntity tx = WalletTransactionEntity.builder()
                .uuid(UUID.randomUUID().toString())
                .walletId(wallet.getId())
                .userId(request.userId())
                .transactionType(TransactionType.WITHDRAWAL)
                .amount(request.amount())
                .fee(networkFee)
                .currency(curr)
                .status(TransactionStatus.COMPLETED)
                .referenceId(txHash)
                .referenceType("BLOCKCHAIN_WITHDRAWAL")
                .description(desc)
                .metadata(metaJson)
                .createdAt(now)
                .completedAt(now)
                .build();
        walletTransactionRepository.save(tx);

        WithdrawFundsResponse response = new WithdrawFundsResponse(
                withdrawalId,
                wallet.getId(),
                request.userId(),
                curr,
                chain,
                request.amount(),
                networkFee,
                netAmount,
                destAddress,
                request.addressTag(),
                txHash,
                TransactionStatus.COMPLETED,
                balance.getAvailable(),
                now
        );

        // 6. Emit event
        if (walletEventPublisher != null) {
            walletEventPublisher.publishWalletEvent(
                    EventTopics.WALLET_WITHDRAWAL_COMPLETED,
                    PlatformEvent.create("oenexa-wallet-service", String.valueOf(request.userId()),
                            txHash, EventTopics.WALLET_WITHDRAWAL_COMPLETED, response)
            );
        }

        return response;
    }

    public List<NetworkFeeDto> getWithdrawalFees(String currency) {
        List<NetworkFeeDto> all = getAllNetworkFees();
        if (currency == null || currency.isBlank()) {
            return all;
        }
        String curr = currency.trim().toUpperCase();
        return all.stream()
                .filter(f -> f.currency().equalsIgnoreCase(curr))
                .toList();
    }

    public List<NetworkFeeDto> getAllNetworkFees() {
        return List.of(
                // USDT Multi-Chain
                new NetworkFeeDto("USDT", "TRC20", "TRON (TRC20)", new BigDecimal("1.00"), new BigDecimal("10.00"), 12, false),
                new NetworkFeeDto("USDT", "ERC20", "Ethereum (ERC20)", new BigDecimal("12.00"), new BigDecimal("30.00"), 12, false),
                new NetworkFeeDto("USDT", "BEP20", "BNB Smart Chain (BEP20)", new BigDecimal("0.80"), new BigDecimal("10.00"), 15, false),
                new NetworkFeeDto("USDT", "SOLANA", "Solana SPL", new BigDecimal("1.00"), new BigDecimal("10.00"), 32, false),

                // Bitcoin
                new NetworkFeeDto("BTC", "BITCOIN", "Bitcoin Native SegWit", new BigDecimal("0.0002"), new BigDecimal("0.0008"), 2, false),

                // Ethereum Multi-Network
                new NetworkFeeDto("ETH", "ETHEREUM", "Ethereum (ERC20)", new BigDecimal("0.0025"), new BigDecimal("0.01"), 12, false),
                new NetworkFeeDto("ETH", "ARBITRUM", "Arbitrum One", new BigDecimal("0.00025"), new BigDecimal("0.003"), 12, false),
                new NetworkFeeDto("ETH", "OPTIMISM", "OP Mainnet", new BigDecimal("0.00025"), new BigDecimal("0.003"), 12, false),

                // Solana
                new NetworkFeeDto("SOL", "SOLANA", "Solana Native", new BigDecimal("0.008"), new BigDecimal("0.05"), 32, false),

                // BNB Chain
                new NetworkFeeDto("BNB", "BSC", "BNB Smart Chain", new BigDecimal("0.001"), new BigDecimal("0.02"), 15, false)
        );
    }

    private NetworkFeeDto resolveFeeSchedule(String currency, String blockchain) {
        String curr = currency.toUpperCase();
        String chain = blockchain.toUpperCase();
        return getAllNetworkFees().stream()
                .filter(f -> f.currency().equalsIgnoreCase(curr) &&
                        (chain.contains(f.blockchain()) || f.blockchain().contains(chain)))
                .findFirst()
                .orElse(new NetworkFeeDto(curr, chain, chain, new BigDecimal("0.0001"), new BigDecimal("0.001"), 12, false));
    }
}