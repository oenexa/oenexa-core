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
import org.oenexa.wallet.service.helper.WalletAssetPolicyHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.oenexa.wallet.util.CryptoAddressGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Manages deposit address generation, on-chain deposit crediting with indexed replay protection,
 * multi-asset USD portfolio aggregation, and validated blockchain withdrawals.
 */
@Service
public class WalletDepositAndWithdrawalService {

    private static final Logger log = LoggerFactory.getLogger(WalletDepositAndWithdrawalService.class);

    private final WalletRepository walletRepository;
    private final WalletBalanceRepository walletBalanceRepository;
    private final WalletTransactionRepository walletTransactionRepository;
    private final WalletAddressRepository walletAddressRepository;
    private final WalletEventPublisher walletEventPublisher;
    private final WalletAssetPolicyHelper helper;

    private static final String NATIVE_ONXC_BINDING_REQUIRED =
            "Native ONXC operations are unavailable until a verified ML-DSA-65 wallet binding and "
                    + "proof-of-possession flow is deployed";

    @Autowired
    public WalletDepositAndWithdrawalService(
            WalletRepository walletRepository,
            WalletBalanceRepository walletBalanceRepository,
            WalletTransactionRepository walletTransactionRepository,
            WalletAddressRepository walletAddressRepository,
            @Autowired(required = false) WalletEventPublisher walletEventPublisher,
            WalletAssetPolicyHelper helper
    ) {
        this.walletRepository = walletRepository;
        this.walletBalanceRepository = walletBalanceRepository;
        this.walletTransactionRepository = walletTransactionRepository;
        this.walletAddressRepository = walletAddressRepository;
        this.walletEventPublisher = walletEventPublisher;
        this.helper = helper;
    }

    @Transactional
    public WalletAddressResponse generateDepositAddress(GenerateDepositAddressRequest request) {
        validateIdentityAndChain(request.userId(), request.currency(), request.blockchain(), "User ID is required to generate deposit address");
        String curr = request.currency().trim().toUpperCase(Locale.ROOT);
        String chain = request.blockchain().trim().toUpperCase(Locale.ROOT);
        rejectNativeOnxcOperationUntilBindingExists(curr, chain);

        WalletEntity wallet = helper.resolveOrCreateSpotWallet(walletRepository, request.userId(), curr);
        helper.getOrInitBalance(walletBalanceRepository, wallet.getId());

        if (walletAddressRepository != null) {
            var existing = walletAddressRepository.findByUserIdAndCurrencyAndBlockchain(request.userId(), curr, chain);
            if (existing.isPresent()) {
                return toAddressResponse(existing.get());
            }
        }

        String label = (request.label() != null && !request.label().isBlank())
                ? request.label().trim()
                : curr + " " + chain + " Deposit Address";
        WalletAddressEntity entity = WalletAddressEntity.builder()
                .walletId(wallet.getId())
                .userId(request.userId())
                .currency(curr)
                .blockchain(chain)
                .address(CryptoAddressGenerator.generateAddress(request.userId(), curr, chain))
                .addressTag(CryptoAddressGenerator.generateAddressTag(request.userId(), chain))
                .isInternal(false)
                .label(label)
                .status(AddressStatus.ACTIVE)
                .createdAt(LocalDateTime.now())
                .build();

        if (walletAddressRepository != null) {
            entity = walletAddressRepository.save(entity);
        }
        WalletAddressResponse response = toAddressResponse(entity);
        publishEvent(EventTopics.WALLET_ADDRESS_GENERATED, request.userId(), UUID.randomUUID().toString(), response);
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
        List<WalletAddressEntity> list = (currency != null && !currency.isBlank())
                ? walletAddressRepository.findByUserIdAndCurrency(userId, currency.trim().toUpperCase(Locale.ROOT))
                : walletAddressRepository.findByUserId(userId);
        return list.stream().map(WalletDepositAndWithdrawalService::toAddressResponse).toList();
    }

    @Transactional
    public DepositFundsResponse depositFunds(DepositFundsRequest request) {
        validateIdentityAndChain(request.userId(), request.currency(), request.blockchain(), "User ID is required");
        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Deposit amount must be strictly greater than zero");
        }
        String curr = request.currency().trim().toUpperCase(Locale.ROOT);
        String chain = request.blockchain().trim().toUpperCase(Locale.ROOT);
        rejectNativeOnxcOperationUntilBindingExists(curr, chain);
        BigDecimal minDeposit = helper.getMinimumDeposit(curr);
        if (request.amount().compareTo(minDeposit) < 0) {
            throw new BusinessException("Deposit amount " + request.amount() + " " + curr
                    + " is below the minimum required threshold of " + minDeposit + " " + curr);
        }

        String txHash = (request.txHash() != null && !request.txHash().isBlank())
                ? request.txHash().trim()
                : "0x" + UUID.randomUUID().toString().replace("-", "");
        if (walletTransactionRepository.existsByReferenceIdIgnoreCase(txHash)) {
            throw new DuplicateResourceException("Deposit transaction with hash " + txHash + " has already been credited");
        }

        WalletEntity wallet = helper.resolveOrCreateSpotWallet(walletRepository, request.userId(), curr);
        if (wallet.getStatus() != WalletStatus.ACTIVE) {
            throw new BusinessException("Target wallet for currency " + curr + " is not active");
        }
        LocalDateTime now = LocalDateTime.now();
        ensureDepositAddressRecorded(request, wallet, curr, chain, now);

        WalletBalanceEntity balance = helper.getOrInitBalance(walletBalanceRepository, wallet.getId());
        balance.setAvailable(balance.getAvailable().add(request.amount()));
        balance.setLastUpdated(now);
        walletBalanceRepository.save(balance);
        wallet.setBalance(balance.getAvailable());
        wallet.setUpdatedAt(now);
        walletRepository.save(wallet);

        String desc = (request.description() != null && !request.description().isBlank())
                ? request.description().trim()
                : "Blockchain deposit of " + request.amount() + " " + curr + " via " + chain;
        String metaJson = helper.toJson(Map.of(
                "network", chain,
                "confirmations", 12,
                "fromAddress", request.fromAddress() != null ? request.fromAddress().trim() : "external_network",
                "toAddress", request.toAddress() != null ? request.toAddress().trim() : "oenexa_vault"
        ));

        walletTransactionRepository.save(WalletTransactionEntity.builder()
                .uuid(UUID.randomUUID().toString())
                .walletId(wallet.getId())
                .userId(request.userId())
                .transactionType(TransactionType.DEPOSIT)
                .amount(request.amount())
                .fee(BigDecimal.ZERO)
                .currency(curr)
                .status(TransactionStatus.COMPLETED)
                .referenceId(txHash)
                .referenceType("BLOCKCHAIN_DEPOSIT")
                .description(desc)
                .metadata(metaJson)
                .createdAt(now)
                .completedAt(now)
                .build());

        DepositFundsResponse response = new DepositFundsResponse(
                "DEP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT),
                wallet.getId(), request.userId(), curr, chain, request.amount(), txHash,
                TransactionStatus.COMPLETED, balance.getAvailable(), balance.getTotal(), now);
        publishEvent(EventTopics.WALLET_DEPOSIT_COMPLETED, request.userId(), txHash, response);
        return response;
    }

    @Transactional(readOnly = true)
    public PortfolioSummaryResponse getPortfolioSummary(Long userId) {
        if (userId == null) {
            throw new BusinessException("User ID is required");
        }
        List<WalletEntity> userWallets = walletRepository.findByUserId(userId);
        if (userWallets.isEmpty()) {
            return new PortfolioSummaryResponse(userId, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, List.of(), LocalDateTime.now());
        }

        BigDecimal totalEquityUsd = BigDecimal.ZERO;
        BigDecimal totalAvailableUsd = BigDecimal.ZERO;
        BigDecimal totalLockedUsd = BigDecimal.ZERO;
        List<PortfolioAssetSummaryDto> assetSummaries = new ArrayList<>();

        for (WalletEntity wallet : userWallets) {
            WalletBalanceEntity bal = helper.getOrInitBalance(walletBalanceRepository, wallet.getId());
            BigDecimal price = helper.getReferenceUsdPrice(wallet.getCurrency());
            BigDecimal totalUsd = bal.getTotal().multiply(price);
            totalEquityUsd = totalEquityUsd.add(totalUsd);
            totalAvailableUsd = totalAvailableUsd.add(bal.getAvailable().multiply(price));
            totalLockedUsd = totalLockedUsd.add(bal.getLocked().multiply(price));
            assetSummaries.add(new PortfolioAssetSummaryDto(
                    wallet.getCurrency(), bal.getAvailable(), bal.getLocked(), bal.getTotal(), price, totalUsd, BigDecimal.ZERO));
        }

        final BigDecimal finalTotalEquity = totalEquityUsd;
        List<PortfolioAssetSummaryDto> calculatedAssets = assetSummaries.stream()
                .map(a -> new PortfolioAssetSummaryDto(
                        a.currency(), a.available(), a.locked(), a.total(), a.usdPrice(), a.usdValue(),
                        finalTotalEquity.compareTo(BigDecimal.ZERO) > 0
                                ? a.usdValue().multiply(new BigDecimal("100")).divide(finalTotalEquity, 2, RoundingMode.HALF_UP)
                                : BigDecimal.ZERO))
                .toList();
        return new PortfolioSummaryResponse(userId, totalEquityUsd, totalAvailableUsd, totalLockedUsd, calculatedAssets, LocalDateTime.now());
    }

    @Transactional
    public WithdrawFundsResponse withdrawFunds(WithdrawFundsRequest request) {
        if (request == null) {
            throw new BusinessException("Withdrawal request cannot be null");
        }
        validateIdentityAndChain(request.userId(), request.currency(), request.blockchain(), "User ID is required");
        if (request.amount() == null || request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Amount must be greater than zero");
        }
        if (request.destinationAddress() == null || request.destinationAddress().isBlank()) {
            throw new BusinessException("Destination address is required");
        }

        String curr = request.currency().trim().toUpperCase(Locale.ROOT);
        String chain = request.blockchain().trim().toUpperCase(Locale.ROOT);
        rejectNativeOnxcOperationUntilBindingExists(curr, chain);
        String destAddress = request.destinationAddress().trim();
        if (!CryptoAddressGenerator.isValidAddress(destAddress, chain)) {
            throw new BusinessException("Invalid destination address '" + destAddress + "' for blockchain " + chain);
        }

        NetworkFeeDto feeSchedule = helper.resolveFeeSchedule(curr, chain);
        if (request.amount().compareTo(feeSchedule.minWithdrawal()) < 0) {
            throw new BusinessException("Withdrawal amount " + request.amount() + " is below minimum required "
                    + feeSchedule.minWithdrawal() + " for " + curr + " on " + chain);
        }
        if (request.amount().compareTo(feeSchedule.fee()) <= 0) {
            throw new BusinessException("Withdrawal amount " + request.amount()
                    + " must be strictly greater than network fee " + feeSchedule.fee());
        }

        WalletEntity wallet = walletRepository.findByUserIdAndWalletTypeAndCurrency(request.userId(), WalletType.SPOT, curr)
                .or(() -> walletRepository.findByUserIdAndCurrency(request.userId(), curr))
                .orElseThrow(() -> new ResourceNotFoundException("Active wallet not found for user "
                        + request.userId() + " and currency " + curr));
        if (wallet.getStatus() != WalletStatus.ACTIVE) {
            throw new BusinessException("Wallet is not active (status: " + wallet.getStatus() + ")");
        }

        WalletBalanceEntity balance = helper.getOrInitBalance(walletBalanceRepository, wallet.getId());
        if (balance.getAvailable().compareTo(request.amount()) < 0) {
            throw new InsufficientBalanceException("Insufficient available balance. Required: "
                    + request.amount() + ", Available: " + balance.getAvailable());
        }

        LocalDateTime now = LocalDateTime.now();
        balance.setAvailable(balance.getAvailable().subtract(request.amount()));
        balance.setLastUpdated(now);
        walletBalanceRepository.save(balance);
        wallet.setBalance(balance.getAvailable());
        wallet.setUpdatedAt(now);
        walletRepository.save(wallet);

        BigDecimal netAmount = request.amount().subtract(feeSchedule.fee());
        String txHash = CryptoAddressGenerator.generateTxHash("0x");
        String desc = (request.description() != null && !request.description().isBlank())
                ? request.description().trim()
                : "Blockchain withdrawal of " + request.amount() + " " + curr + " (Net: " + netAmount + ") to " + destAddress;
        String metaJson = helper.toJson(Map.of(
                "network", chain,
                "fee", feeSchedule.fee().toPlainString(),
                "netAmount", netAmount.toPlainString(),
                "toAddress", destAddress,
                "tag", request.addressTag() != null ? request.addressTag().trim() : ""
        ));

        walletTransactionRepository.save(WalletTransactionEntity.builder()
                .uuid(UUID.randomUUID().toString())
                .walletId(wallet.getId())
                .userId(request.userId())
                .transactionType(TransactionType.WITHDRAWAL)
                .amount(request.amount())
                .fee(feeSchedule.fee())
                .currency(curr)
                .status(TransactionStatus.COMPLETED)
                .referenceId(txHash)
                .referenceType("BLOCKCHAIN_WITHDRAWAL")
                .description(desc)
                .metadata(metaJson)
                .createdAt(now)
                .completedAt(now)
                .build());

        WithdrawFundsResponse response = new WithdrawFundsResponse(
                "WTH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT),
                wallet.getId(), request.userId(), curr, chain, request.amount(),
                feeSchedule.fee(), netAmount, destAddress, request.addressTag(),
                txHash, TransactionStatus.COMPLETED, balance.getAvailable(), now);
        publishEvent(EventTopics.WALLET_WITHDRAWAL_COMPLETED, request.userId(), txHash, response);
        return response;
    }

    public List<NetworkFeeDto> getWithdrawalFees(String currency) {
        return helper.getWithdrawalFees(currency);
    }

    private void ensureDepositAddressRecorded(
            DepositFundsRequest request, WalletEntity wallet, String curr, String chain, LocalDateTime now) {
        if (walletAddressRepository == null) {
            return;
        }
        rejectNativeOnxcOperationUntilBindingExists(curr, chain);
        walletAddressRepository.findByUserIdAndCurrencyAndBlockchain(request.userId(), curr, chain)
                .orElseGet(() -> {
                    String addr = (request.toAddress() != null && !request.toAddress().isBlank())
                            ? request.toAddress().trim()
                            : CryptoAddressGenerator.generateAddress(request.userId(), curr, chain);
                    return walletAddressRepository.save(WalletAddressEntity.builder()
                            .walletId(wallet.getId())
                            .userId(request.userId())
                            .currency(curr)
                            .blockchain(chain)
                            .address(addr)
                            .addressTag(CryptoAddressGenerator.generateAddressTag(request.userId(), chain))
                            .isInternal(false)
                            .label(curr + " " + chain + " Deposit Address")
                            .status(AddressStatus.ACTIVE)
                            .createdAt(now)
                            .build());
                });
    }

    private static void validateIdentityAndChain(Long userId, String currency, String blockchain, String userMsg) {
        if (userId == null) {
            throw new BusinessException(userMsg);
        }
        if (currency == null || currency.isBlank()) {
            throw new BusinessException("Currency is required");
        }
        if (blockchain == null || blockchain.isBlank()) {
            throw new BusinessException("Blockchain network is required");
        }
    }

    private static void rejectNativeOnxcOperationUntilBindingExists(String currency, String blockchain) {
        if (CryptoAddressGenerator.isOenexaNativeNetwork(currency, blockchain)) {
            log.warn("event=PQC_NATIVE_OPERATION_REJECTED currency={} blockchain={} reason=unverified_wallet_binding",
                    currency, blockchain);
            throw new BusinessException(NATIVE_ONXC_BINDING_REQUIRED);
        }
    }

    private static WalletAddressResponse toAddressResponse(WalletAddressEntity e) {
        return new WalletAddressResponse(e.getId(), e.getWalletId(), e.getUserId(), e.getCurrency(),
                e.getBlockchain(), e.getAddress(), e.getAddressTag(), e.getLabel(), e.getStatus(), e.getCreatedAt());
    }

    private void publishEvent(String eventType, Long userId, String correlationId, Object payload) {
        if (walletEventPublisher != null) {
            walletEventPublisher.publishWalletEvent(
                    eventType,
                    PlatformEvent.create("oenexa-wallet-service", String.valueOf(userId), correlationId, eventType, payload));
        }
    }
}
