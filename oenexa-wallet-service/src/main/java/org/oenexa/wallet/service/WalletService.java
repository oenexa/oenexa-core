package org.oenexa.wallet.service;

import org.oenexa.common.exception.DuplicateResourceException;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.wallet.dto.*;
import org.oenexa.wallet.entity.WalletBalanceEntity;
import org.oenexa.wallet.entity.WalletEntity;
import org.oenexa.wallet.entity.WalletEntity.WalletStatus;
import org.oenexa.wallet.entity.WalletEntity.WalletType;
import org.oenexa.wallet.kafka.WalletEventPublisher;
import org.oenexa.wallet.repository.WalletAddressRepository;
import org.oenexa.wallet.repository.WalletBalanceRepository;
import org.oenexa.wallet.repository.WalletRepository;
import org.oenexa.wallet.repository.WalletTransactionRepository;
import org.oenexa.wallet.service.helper.WalletAssetPolicyHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Primary WalletService orchestrating wallet lifecycle management and delegating transfers,
 * custody locking, multi-chain deposits, and withdrawals to single-responsibility services.
 */
@Service
public class WalletService {

    private final WalletRepository walletRepository;
    private final WalletBalanceRepository walletBalanceRepository;
    private final WalletAssetPolicyHelper helper;
    private final WalletTransferAndLockService transferAndLockService;
    private final WalletDepositAndWithdrawalService depositAndWithdrawalService;

    public WalletService(
            WalletRepository walletRepository,
            WalletBalanceRepository walletBalanceRepository,
            WalletTransactionRepository walletTransactionRepository,
            WalletAddressRepository walletAddressRepository,
            WalletEventPublisher walletEventPublisher
    ) {
        this.walletRepository = walletRepository;
        this.walletBalanceRepository = walletBalanceRepository;
        this.helper = new WalletAssetPolicyHelper();
        this.transferAndLockService = new WalletTransferAndLockService(
                walletRepository, walletBalanceRepository, walletTransactionRepository, this.helper);
        this.depositAndWithdrawalService = new WalletDepositAndWithdrawalService(
                walletRepository, walletBalanceRepository, walletTransactionRepository,
                walletAddressRepository, walletEventPublisher, this.helper);
    }

    @Autowired
    public WalletService(
            WalletRepository walletRepository,
            WalletBalanceRepository walletBalanceRepository,
            WalletAssetPolicyHelper helper,
            WalletTransferAndLockService transferAndLockService,
            WalletDepositAndWithdrawalService depositAndWithdrawalService
    ) {
        this.walletRepository = walletRepository;
        this.walletBalanceRepository = walletBalanceRepository;
        this.helper = helper;
        this.transferAndLockService = transferAndLockService;
        this.depositAndWithdrawalService = depositAndWithdrawalService;
    }

    public List<WalletEntity> getWallets(Long userId) {
        return walletRepository.findByUserId(userId);
    }

    @Transactional
    public WalletResponse createWallet(CreateWalletRequest request) {
        String currency = request.getCurrency().trim().toUpperCase(Locale.ROOT);
        walletRepository.findByUserIdAndWalletTypeAndCurrency(request.getUserId(), request.getWalletType(), currency)
                .ifPresent(existing -> {
                    throw new DuplicateResourceException("Wallet already exists for user " + request.getUserId()
                            + " with type " + request.getWalletType() + " and currency " + currency);
                });

        LocalDateTime now = LocalDateTime.now();
        WalletEntity savedWallet = walletRepository.save(WalletEntity.builder()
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
                .build());

        WalletBalanceEntity savedBalance = walletBalanceRepository.save(WalletBalanceEntity.builder()
                .walletId(savedWallet.getId())
                .available(BigDecimal.ZERO)
                .locked(BigDecimal.ZERO)
                .lastUpdated(now)
                .build());
        return toResponse(savedWallet, savedBalance);
    }

    @Transactional(readOnly = true)
    public WalletResponse getWalletById(Long id) {
        WalletEntity wallet = walletRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", "id", id));
        return toResponse(wallet, helper.getOrInitBalance(walletBalanceRepository, wallet.getId()));
    }

    @Transactional(readOnly = true)
    public WalletResponse getWalletByUuid(String uuid) {
        WalletEntity wallet = walletRepository.findByUuid(uuid)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", "uuid", uuid));
        return toResponse(wallet, helper.getOrInitBalance(walletBalanceRepository, wallet.getId()));
    }

    @Transactional(readOnly = true)
    public List<WalletResponse> getUserWallets(Long userId, WalletType walletType) {
        List<WalletEntity> wallets = walletType != null
                ? walletRepository.findByUserIdAndWalletType(userId, walletType)
                : walletRepository.findByUserId(userId);
        return wallets.stream()
                .map(w -> toResponse(w, helper.getOrInitBalance(walletBalanceRepository, w.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public WalletBalanceResponse getWalletBalance(Long walletId) {
        WalletEntity wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", "id", walletId));
        return WalletTransferAndLockService.toBalanceResponse(
                wallet, helper.getOrInitBalance(walletBalanceRepository, walletId));
    }

    @Transactional
    public WalletResponse updateWalletStatus(Long walletId, WalletStatus status) {
        WalletEntity wallet = walletRepository.findById(walletId)
                .orElseThrow(() -> new ResourceNotFoundException("Wallet", "id", walletId));
        wallet.setStatus(status);
        wallet.setUpdatedAt(LocalDateTime.now());
        WalletEntity updated = walletRepository.save(wallet);
        return toResponse(updated, helper.getOrInitBalance(walletBalanceRepository, walletId));
    }

    @Transactional
    public void addBalance(Long userId, String currency, BigDecimal amount) {
        transferAndLockService.addBalance(userId, currency, amount);
    }

    @Transactional
    public WalletBalanceResponse lockBalance(Long walletId, BigDecimal amount, String reason) {
        return transferAndLockService.lockBalance(walletId, amount, reason);
    }

    @Transactional
    public WalletBalanceResponse unlockBalance(Long walletId, BigDecimal amount, String reason) {
        return transferAndLockService.unlockBalance(walletId, amount, reason);
    }

    @Transactional
    public WalletTransferResponse transfer(WalletTransferRequest request) {
        return transferAndLockService.transfer(request);
    }

    @Transactional(readOnly = true)
    public List<WalletTransactionResponse> getWalletTransactions(Long walletId) {
        return transferAndLockService.getWalletTransactions(walletId);
    }

    @Transactional
    public WalletAddressResponse generateDepositAddress(GenerateDepositAddressRequest request) {
        return depositAndWithdrawalService.generateDepositAddress(request);
    }

    @Transactional(readOnly = true)
    public List<WalletAddressResponse> getDepositAddresses(Long userId, String currency) {
        return depositAndWithdrawalService.getDepositAddresses(userId, currency);
    }

    @Transactional
    public DepositFundsResponse depositFunds(DepositFundsRequest request) {
        return depositAndWithdrawalService.depositFunds(request);
    }

    @Transactional(readOnly = true)
    public PortfolioSummaryResponse getPortfolioSummary(Long userId) {
        return depositAndWithdrawalService.getPortfolioSummary(userId);
    }

    @Transactional
    public WithdrawFundsResponse withdrawFunds(WithdrawFundsRequest request) {
        return depositAndWithdrawalService.withdrawFunds(request);
    }

    public List<NetworkFeeDto> getWithdrawalFees(String currency) {
        return depositAndWithdrawalService.getWithdrawalFees(currency);
    }

    private static WalletResponse toResponse(WalletEntity wallet, WalletBalanceEntity balance) {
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
