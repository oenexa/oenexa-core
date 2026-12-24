package org.oenexa.common.catalog;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dynamically loads the unified platform coin list and per-coin market, fee,
 * supply, confirmation, and EVM contract metadata from JSON
 * ({@code classpath:/coins-catalog.json} or external file via {@code OENEXA_COINS_CATALOG_PATH}).
 */
public final class CoinCatalog {

    private static final String CLASSPATH_RESOURCE = "/coins-catalog.json";
    private static final String EXTERNAL_PATH_ENV = "OENEXA_COINS_CATALOG_PATH";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final CatalogData INSTANCE = load(
            System.getProperty(EXTERNAL_PATH_ENV), System.getenv(EXTERNAL_PATH_ENV), CLASSPATH_RESOURCE);

    private CoinCatalog() {
    }

    public static CatalogData get() {
        return INSTANCE;
    }

    public static CatalogData load(String property, String environment, String classpathResource) {
        String externalPath = property == null || property.isBlank() ? environment : property;
        try {
            if (externalPath != null && !externalPath.isBlank()) {
                try (InputStream external = Files.newInputStream(Path.of(externalPath))) {
                    return validate(MAPPER.readValue(external, CatalogData.class));
                }
            }
            try (InputStream in = CoinCatalog.class.getResourceAsStream(classpathResource)) {
                if (in == null) {
                    throw new IllegalStateException("Missing classpath resource: " + classpathResource);
                }
                return validate(MAPPER.readValue(in, CatalogData.class));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load coin JSON catalog", e);
        }
    }

    private static CatalogData validate(CatalogData data) {
        if (data == null || data.coins() == null || data.coins().isEmpty()) {
            throw new IllegalStateException("Coin catalog must contain at least one coin");
        }
        return data;
    }

    public static Optional<CoinSpec> findCoin(String symbol) {
        return findCoin(INSTANCE, symbol);
    }

    public static Optional<CoinSpec> findCoin(CatalogData data, String symbol) {
        if (symbol == null || symbol.isBlank()) {
            return Optional.empty();
        }
        String normalized = symbol.trim().toUpperCase(Locale.ROOT);
        return data.coins().stream()
                .filter(c -> normalized.equalsIgnoreCase(c.symbol()))
                .findFirst();
    }

    public static ConcurrentHashMap<String, BigDecimal> assetPricesUsdMap() {
        return assetPricesUsdMap(INSTANCE);
    }

    public static ConcurrentHashMap<String, BigDecimal> assetPricesUsdMap(CatalogData data) {
        ConcurrentHashMap<String, BigDecimal> prices = new ConcurrentHashMap<>();
        for (CoinSpec coin : data.coins()) {
            if (coin.priceUsd() != null) {
                prices.put(coin.symbol().toUpperCase(Locale.ROOT), coin.priceUsd());
            }
        }
        return prices;
    }

    public static ConcurrentHashMap<String, BigDecimal> pairFallbackPricesMap() {
        return pairFallbackPricesMap(INSTANCE);
    }

    public static ConcurrentHashMap<String, BigDecimal> pairFallbackPricesMap(CatalogData data) {
        ConcurrentHashMap<String, BigDecimal> prices = new ConcurrentHashMap<>();
        for (CoinSpec coin : data.coins()) {
            if (coin.pair() != null && !coin.pair().isBlank() && coin.pairFallbackPrice() != null) {
                prices.put(coin.pair().toUpperCase(Locale.ROOT), coin.pairFallbackPrice());
            }
        }
        return prices;
    }

    public static ConcurrentHashMap<String, BigDecimal> withdrawalFeesMap() {
        return withdrawalFeesMap(INSTANCE);
    }

    public static ConcurrentHashMap<String, BigDecimal> withdrawalFeesMap(CatalogData data) {
        ConcurrentHashMap<String, BigDecimal> fees = new ConcurrentHashMap<>();
        for (CoinSpec coin : data.coins()) {
            if (coin.withdrawalFee() != null) {
                fees.put(coin.symbol().toUpperCase(Locale.ROOT), coin.withdrawalFee());
            }
        }
        return fees;
    }

    public static Map<String, BigDecimal> minDepositsMap() {
        return minDepositsMap(INSTANCE);
    }

    public static Map<String, BigDecimal> minDepositsMap(CatalogData data) {
        Map<String, BigDecimal> deposits = new LinkedHashMap<>();
        for (CoinSpec coin : data.coins()) {
            if (coin.minDeposit() != null) {
                deposits.put(coin.symbol().toUpperCase(Locale.ROOT), coin.minDeposit());
            }
        }
        return Map.copyOf(deposits);
    }

    public static ConcurrentHashMap<String, Integer> networkConfirmationsMap() {
        return networkConfirmationsMap(INSTANCE);
    }

    public static ConcurrentHashMap<String, Integer> networkConfirmationsMap(CatalogData data) {
        return data.networkConfirmations() == null
                ? new ConcurrentHashMap<>()
                : new ConcurrentHashMap<>(data.networkConfirmations());
    }

    public static List<NetworkFeeSpec> networkFees() {
        return networkFees(INSTANCE);
    }

    public static List<NetworkFeeSpec> networkFees(CatalogData data) {
        return data.coins().stream()
                .filter(c -> c.networkFees() != null)
                .flatMap(c -> c.networkFees().stream())
                .toList();
    }

    public static List<String> defaultPairSymbols() {
        return defaultPairSymbols(INSTANCE);
    }

    public static List<String> defaultPairSymbols(CatalogData data) {
        return data.coins().stream()
                .map(CoinSpec::pair)
                .filter(Objects::nonNull)
                .filter(p -> !p.isBlank())
                .toList();
    }

    public static Map<String, BigDecimal> circulatingSuppliesMap() {
        return circulatingSuppliesMap(INSTANCE);
    }

    public static Map<String, BigDecimal> circulatingSuppliesMap(CatalogData data) {
        Map<String, BigDecimal> supplies = new LinkedHashMap<>();
        for (CoinSpec coin : data.coins()) {
            if (coin.marketStats() != null && coin.marketStats().circulatingSupply() != null) {
                supplies.put(coin.symbol().toUpperCase(Locale.ROOT), coin.marketStats().circulatingSupply());
            }
        }
        return Map.copyOf(supplies);
    }

    public static Map<String, BigDecimal> totalSuppliesMap() {
        return totalSuppliesMap(INSTANCE);
    }

    public static Map<String, BigDecimal> totalSuppliesMap(CatalogData data) {
        Map<String, BigDecimal> supplies = new LinkedHashMap<>();
        for (CoinSpec coin : data.coins()) {
            if (coin.marketStats() != null && coin.marketStats().totalSupply() != null) {
                supplies.put(coin.symbol().toUpperCase(Locale.ROOT), coin.marketStats().totalSupply());
            }
        }
        return Map.copyOf(supplies);
    }

    public static Map<String, EvmContractMeta> evmContractsMap() {
        return evmContractsMap(INSTANCE);
    }

    public static Map<String, EvmContractMeta> evmContractsMap(CatalogData data) {
        Map<String, EvmContractMeta> contracts = new LinkedHashMap<>();
        for (CoinSpec coin : data.coins()) {
            if (coin.evmContracts() != null) {
                for (EvmContractSpec spec : coin.evmContracts()) {
                    contracts.put(
                            spec.address().toLowerCase(Locale.ROOT),
                            new EvmContractMeta(coin.symbol().toUpperCase(Locale.ROOT), spec.decimals())
                    );
                }
            }
        }
        return Map.copyOf(contracts);
    }

    public record CatalogData(
            Map<String, Integer> networkConfirmations,
            List<CoinSpec> coins
    ) {
    }

    public record CoinSpec(
            String symbol,
            String name,
            String pair,
            BigDecimal priceUsd,
            BigDecimal pairFallbackPrice,
            BigDecimal minDeposit,
            BigDecimal withdrawalFee,
            MarketStatsSpec marketStats,
            List<NetworkFeeSpec> networkFees,
            List<EvmContractSpec> evmContracts
    ) {
    }

    public record MarketStatsSpec(
            BigDecimal price,
            BigDecimal change24h,
            BigDecimal high24h,
            BigDecimal low24h,
            BigDecimal volume24h,
            BigDecimal marketCap,
            BigDecimal circulatingSupply,
            BigDecimal totalSupply,
            BigDecimal maxSupply
    ) {
    }

    public record NetworkFeeSpec(
            String currency,
            String blockchain,
            String networkName,
            BigDecimal withdrawalFee,
            BigDecimal minWithdrawal,
            int confirmations,
            boolean memoRequired
    ) {
    }

    public record EvmContractSpec(
            String address,
            int decimals
    ) {
    }

    public record EvmContractMeta(
            String currency,
            int decimals
    ) {
    }
}
