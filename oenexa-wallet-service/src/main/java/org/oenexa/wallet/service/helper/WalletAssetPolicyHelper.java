package org.oenexa.wallet.service.helper;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.oenexa.common.catalog.CoinCatalog;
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

    private static final Map<String, BigDecimal> MIN_DEPOSITS = CoinCatalog.minDepositsMap();

    private static final Map<String, BigDecimal> REFERENCE_USD_PRICES = CoinCatalog.assetPricesUsdMap();

    private static final List<NetworkFeeDto> NETWORK_FEES = CoinCatalog.networkFees().stream()
            .map(spec -> new NetworkFeeDto(
                    spec.currency(),
                    spec.blockchain(),
                    spec.networkName(),
                    spec.withdrawalFee(),
                    spec.minWithdrawal(),
                    spec.confirmations(),
                    spec.memoRequired()))
            .toList();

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
