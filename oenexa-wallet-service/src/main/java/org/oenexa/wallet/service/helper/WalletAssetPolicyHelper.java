package org.oenexa.wallet.service.helper;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.oenexa.wallet.dto.NetworkFeeDto;
import org.oenexa.wallet.entity.WalletBalanceEntity;
import org.oenexa.wallet.entity.WalletEntity;
import org.oenexa.wallet.entity.WalletEntity.WalletStatus;
import org.oenexa.wallet.entity.WalletEntity.WalletType;
import org.oenexa.wallet.repository.WalletBalanceRepository;
import org.oenexa.wallet.repository.WalletRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Shared policy tables (minimum deposits, network fee schedules, reference USD rates),
 * spot-wallet lookup/initialization, and safe Jackson metadata serialization.
 */
@Component
public class WalletAssetPolicyHelper {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static final Map<String, BigDecimal> MIN_DEPOSITS = Map.of(
            "USDT", new BigDecimal("10.00"),
            "USDC", new BigDecimal("10.00"),
            "USD", new BigDecimal("10.00"),
            "BTC", new BigDecimal("0.0001"),
            "ETH", new BigDecimal("0.005"),
            "SOL", new BigDecimal("0.05"),
            "BNB", new BigDecimal("0.01")
    );

    private static final Map<String, BigDecimal> REFERENCE_USD_PRICES = Map.of(
            "BTC", new BigDecimal("68500.00"),
            "ETH", new BigDecimal("3550.00"),
            "SOL", new BigDecimal("185.00"),
            "BNB", new BigDecimal("595.00")
    );

    private static final List<NetworkFeeDto> NETWORK_FEES = List.of(
            new NetworkFeeDto("USDT", "TRC20", "TRON (TRC20)", new BigDecimal("1.00"), new BigDecimal("10.00"), 12, false),
            new NetworkFeeDto("USDT", "ERC20", "Ethereum (ERC20)", new BigDecimal("12.00"), new BigDecimal("30.00"), 12, false),
            new NetworkFeeDto("USDT", "BEP20", "BNB Smart Chain (BEP20)", new BigDecimal("0.80"), new BigDecimal("10.00"), 15, false),
            new NetworkFeeDto("USDT", "SOLANA", "Solana SPL", new BigDecimal("1.00"), new BigDecimal("10.00"), 32, false),
            new NetworkFeeDto("BTC", "BITCOIN", "Bitcoin Native SegWit", new BigDecimal("0.0002"), new BigDecimal("0.0008"), 2, false),
            new NetworkFeeDto("ETH", "ETHEREUM", "Ethereum (ERC20)", new BigDecimal("0.0025"), new BigDecimal("0.01"), 12, false),
            new NetworkFeeDto("ETH", "ARBITRUM", "Arbitrum One", new BigDecimal("0.00025"), new BigDecimal("0.003"), 12, false),
            new NetworkFeeDto("ETH", "OPTIMISM", "OP Mainnet", new BigDecimal("0.00025"), new BigDecimal("0.003"), 12, false),
            new NetworkFeeDto("SOL", "SOLANA", "Solana Native", new BigDecimal("0.008"), new BigDecimal("0.05"), 32, false),
            new NetworkFeeDto("BNB", "BSC", "BNB Smart Chain", new BigDecimal("0.001"), new BigDecimal("0.02"), 15, false)
    );

    public BigDecimal getMinimumDeposit(String currency) {
        return MIN_DEPOSITS.getOrDefault(currency.toUpperCase(Locale.ROOT), new BigDecimal("0.0001"));
    }

    public BigDecimal getReferenceUsdPrice(String currency) {
        return REFERENCE_USD_PRICES.getOrDefault(currency.toUpperCase(Locale.ROOT), BigDecimal.ONE);
    }

    public List<NetworkFeeDto> getAllNetworkFees() {
        return NETWORK_FEES;
    }

    public List<NetworkFeeDto> getWithdrawalFees(String currency) {
        if (currency == null || currency.isBlank()) {
            return NETWORK_FEES;
        }
        String curr = currency.trim().toUpperCase(Locale.ROOT);
        return NETWORK_FEES.stream()
                .filter(f -> f.currency().equalsIgnoreCase(curr))
                .toList();
    }

    public NetworkFeeDto resolveFeeSchedule(String currency, String blockchain) {
        String curr = currency.toUpperCase(Locale.ROOT);
        String chain = blockchain.toUpperCase(Locale.ROOT);
        return NETWORK_FEES.stream()
                .filter(f -> f.currency().equalsIgnoreCase(curr)
                        && (chain.contains(f.blockchain()) || f.blockchain().contains(chain)))
                .findFirst()
                .orElse(new NetworkFeeDto(curr, chain, chain, new BigDecimal("0.0001"), new BigDecimal("0.001"), 12, false));
    }

    public WalletEntity resolveOrCreateSpotWallet(WalletRepository walletRepository, Long userId, String currency) {
        return walletRepository.findByUserIdAndWalletTypeAndCurrency(userId, WalletType.SPOT, currency)
                .or(() -> walletRepository.findByUserId(userId).stream()
                        .filter(w -> currency.equalsIgnoreCase(w.getCurrency()))
                        .findFirst())
                .orElseGet(() -> {
                    LocalDateTime now = LocalDateTime.now();
                    WalletEntity created = WalletEntity.builder()
                            .uuid(UUID.randomUUID().toString())
                            .userId(userId)
                            .walletType(WalletType.SPOT)
                            .currency(currency)
                            .status(WalletStatus.ACTIVE)
                            .isDefault(true)
                            .balance(BigDecimal.ZERO)
                            .lockedBalance(BigDecimal.ZERO)
                            .createdAt(now)
                            .updatedAt(now)
                            .build();
                    return walletRepository.save(created);
                });
    }

    public WalletBalanceEntity getOrInitBalance(WalletBalanceRepository walletBalanceRepository, Long walletId) {
        return walletBalanceRepository.findByWalletId(walletId)
                .orElseGet(() -> walletBalanceRepository.save(WalletBalanceEntity.builder()
                        .walletId(walletId)
                        .available(BigDecimal.ZERO)
                        .locked(BigDecimal.ZERO)
                        .lastUpdated(LocalDateTime.now())
                        .build()));
    }

    public String toJson(Map<String, Object> fields) {
        try {
            return OBJECT_MAPPER.writeValueAsString(fields);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize wallet transaction metadata", ex);
        }
    }
}
