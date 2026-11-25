package org.oenexa.wallet.service;

import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.wallet.dto.UserWalletProvisionResponse;
import org.oenexa.wallet.dto.UserWalletSummaryDto;
import org.oenexa.wallet.entity.WalletAddressEntity;
import org.oenexa.wallet.entity.WalletAddressEntity.AddressStatus;
import org.oenexa.wallet.entity.WalletBalanceEntity;
import org.oenexa.wallet.entity.WalletEntity;
import org.oenexa.wallet.entity.WalletEntity.WalletStatus;
import org.oenexa.wallet.entity.WalletEntity.WalletType;
import org.oenexa.wallet.kafka.WalletEventPublisher;
import org.oenexa.wallet.repository.WalletAddressRepository;
import org.oenexa.wallet.repository.WalletBalanceRepository;
import org.oenexa.wallet.repository.WalletRepository;
import org.oenexa.wallet.util.CryptoAddressGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class UserWalletProvisioningService {

    private static final Logger log = LoggerFactory.getLogger(UserWalletProvisioningService.class);

    // Standard Multi-Chain Network Definitions for All 15 Premier Assets
    public record NetworkSpec(String currency, String blockchain) {}

    public static final List<NetworkSpec> SUPPORTED_NETWORKS = List.of(
            new NetworkSpec("BTC", "Bitcoin"),
            new NetworkSpec("ETH", "Ethereum"),
            new NetworkSpec("USDT", "Ethereum"),
            new NetworkSpec("USDT", "Tron"),
            new NetworkSpec("USDT", "BNB Chain"),
            new NetworkSpec("USDT", "Solana"),
            new NetworkSpec("USDC", "Ethereum"),
            new NetworkSpec("USDC", "Solana"),
            new NetworkSpec("USDC", "Polygon"),
            new NetworkSpec("BNB", "BNB Chain"),
            new NetworkSpec("SOL", "Solana"),
            new NetworkSpec("TRX", "Tron"),
            new NetworkSpec("XRP", "Ripple"),
            new NetworkSpec("MATIC", "Polygon"),
            new NetworkSpec("DOGE", "Dogecoin"),
            new NetworkSpec("ADA", "Cardano"),
            new NetworkSpec("AVAX", "Avalanche"),
            new NetworkSpec("DOT", "Polkadot"),
            new NetworkSpec("LINK", "Ethereum"),
            new NetworkSpec("ATOM", "Cosmos")
    );

    private final WalletRepository walletRepository;
    private final WalletBalanceRepository walletBalanceRepository;
    private final WalletAddressRepository walletAddressRepository;
    private final WalletEventPublisher walletEventPublisher;

    public UserWalletProvisioningService(WalletRepository walletRepository,
                                         WalletBalanceRepository walletBalanceRepository,
                                         WalletAddressRepository walletAddressRepository,
                                         @Autowired(required = false) WalletEventPublisher walletEventPublisher) {
        this.walletRepository = walletRepository;
        this.walletBalanceRepository = walletBalanceRepository;
        this.walletAddressRepository = walletAddressRepository;
        this.walletEventPublisher = walletEventPublisher;
    }

    @Transactional
    public UserWalletProvisionResponse provisionUserWallets(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID cannot be null for wallet provisioning");
        }

        log.info("Triggering institutional multi-coin wallet generation for verified user ID={}", userId);
        LocalDateTime now = LocalDateTime.now();
        List<UserWalletSummaryDto> provisionedWallets = new ArrayList<>();

        for (NetworkSpec spec : SUPPORTED_NETWORKS) {
            String curr = spec.currency();
            String chain = spec.blockchain();

            // 1. Locate or create Spot Wallet for currency
            WalletEntity wallet = walletRepository.findByUserIdAndWalletTypeAndCurrency(userId, WalletType.SPOT, curr)
                    .orElseGet(() -> {
                        WalletEntity newWallet = WalletEntity.builder()
                                .uuid(UUID.randomUUID().toString())
                                .userId(userId)
                                .currency(curr)
                                .walletType(WalletType.SPOT)
                                .status(WalletStatus.ACTIVE)
                                .isDefault(true)
                                .balance(BigDecimal.ZERO)
                                .lockedBalance(BigDecimal.ZERO)
                                .createdAt(now)
                                .updatedAt(now)
                                .build();
                        WalletEntity saved = walletRepository.save(newWallet);

                        walletBalanceRepository.save(WalletBalanceEntity.builder()
                                .walletId(saved.getId())
                                .available(BigDecimal.ZERO)
                                .locked(BigDecimal.ZERO)
                                .lastUpdated(now)
                                .build());

                        publishEvent(EventTopics.WALLET_CREATED, userId, Map.of(
                                "userId", userId,
                                "walletId", saved.getId(),
                                "currency", curr,
                                "walletType", WalletType.SPOT.name(),
                                "status", WalletStatus.ACTIVE.name(),
                                "timestamp", now.toString()
                        ));
                        return saved;
                    });

            // 2. Check if address already exists for this (user, currency, chain)
            Optional<WalletAddressEntity> existing = walletAddressRepository.findByUserIdAndCurrencyAndBlockchain(userId, curr, chain);
            WalletAddressEntity addrEntity;
            if (existing.isPresent()) {
                addrEntity = existing.get();
            } else {
                // Generate deterministic cryptographic address
                String address = CryptoAddressGenerator.generateAddress(userId, curr, chain);
                String tag = CryptoAddressGenerator.generateAddressTag(userId, chain);

                addrEntity = WalletAddressEntity.builder()
                        .walletId(wallet.getId())
                        .userId(userId)
                        .currency(curr)
                        .blockchain(chain)
                        .address(address)
                        .addressTag(tag)
                        .isInternal(true)
                        .label("User " + curr + " " + chain + " Deposit Address")
                        .status(AddressStatus.ACTIVE)
                        .createdAt(now)
                        .build();

                addrEntity = walletAddressRepository.save(addrEntity);

                // Publish wallet.assigned event
                publishEvent(EventTopics.WALLET_ASSIGNED, userId, Map.of(
                        "userId", userId,
                        "walletId", wallet.getId(),
                        "currency", curr,
                        "blockchain", chain,
                        "address", address,
                        "addressTag", tag != null ? tag : "",
                        "timestamp", now.toString()
                ));

                // Publish wallet.activated event
                publishEvent(EventTopics.WALLET_ACTIVATED, userId, Map.of(
                        "userId", userId,
                        "walletId", wallet.getId(),
                        "currency", curr,
                        "blockchain", chain,
                        "address", address,
                        "status", "ACTIVE",
                        "timestamp", now.toString()
                ));
            }

            provisionedWallets.add(UserWalletSummaryDto.builder()
                    .walletId(wallet.getId())
                    .currency(curr)
                    .blockchain(chain)
                    .address(addrEntity.getAddress())
                    .addressTag(addrEntity.getAddressTag())
                    .status(addrEntity.getStatus() != null ? addrEntity.getStatus().name() : "ACTIVE")
                    .createdAt(addrEntity.getCreatedAt())
                    .build());
        }

        log.info("Successfully provisioned {} wallet addresses across 15 premier assets for user ID={}",
                provisionedWallets.size(), userId);

        return UserWalletProvisionResponse.builder()
                .userId(userId)
                .provisionedAddressesCount(provisionedWallets.size())
                .status("ACTIVE")
                .wallets(provisionedWallets)
                .provisionedAt(now)
                .build();
    }

    @Transactional(readOnly = true)
    public List<UserWalletSummaryDto> getUserAddresses(Long userId) {
        List<WalletAddressEntity> list = walletAddressRepository.findByUserId(userId);
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        return list.stream()
                .map(a -> UserWalletSummaryDto.builder()
                        .walletId(a.getWalletId())
                        .currency(a.getCurrency())
                        .blockchain(a.getBlockchain())
                        .address(a.getAddress())
                        .addressTag(a.getAddressTag())
                        .status(a.getStatus() != null ? a.getStatus().name() : "ACTIVE")
                        .createdAt(a.getCreatedAt())
                        .build())
                .toList();
    }

    private void publishEvent(String eventType, Long userId, Object payload) {
        if (walletEventPublisher != null) {
            walletEventPublisher.publishWalletEvent(
                    eventType,
                    PlatformEvent.create("oenexa-wallet-service", String.valueOf(userId),
                            UUID.randomUUID().toString(), eventType, payload)
            );
        }
    }
}
