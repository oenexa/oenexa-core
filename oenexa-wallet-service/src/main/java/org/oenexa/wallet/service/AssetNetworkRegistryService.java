package org.oenexa.wallet.service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.oenexa.wallet.entity.SupportedAssetNetworkEntity;
import org.oenexa.wallet.repository.SupportedAssetNetworkRepository;
import org.oenexa.wallet.util.AddressFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Database-backed token and blockchain network registry.
 *
 * <p>Loads enabled entries from {@code supported_asset_networks} into a thread-safe
 * in-memory cache and registers itself with {@link AddressFormat} so new tokens and
 * networks can be added or updated in the database without code changes.
 */
@Service
public class AssetNetworkRegistryService implements AddressFormat.RegistryProvider {

    private static final Logger log = LoggerFactory.getLogger(AssetNetworkRegistryService.class);

    private final Supplier<List<SupportedAssetNetworkEntity>> enabledNetworks;
    private final Map<String, SupportedAssetNetworkEntity> byCurrencyAndChain = new ConcurrentHashMap<>();
    private final Map<String, SupportedAssetNetworkEntity> byChain = new ConcurrentHashMap<>();
    private final Map<String, SupportedAssetNetworkEntity> byCurrency = new ConcurrentHashMap<>();

    @Autowired
    public AssetNetworkRegistryService(SupportedAssetNetworkRepository repository) {
        this(repository::findByEnabledTrue);
    }

    AssetNetworkRegistryService(Supplier<List<SupportedAssetNetworkEntity>> enabledNetworks) {
        this.enabledNetworks = enabledNetworks;
    }

    @PostConstruct
    public void init() {
        refresh();
        AddressFormat.setRegistryProvider(this);
    }

    @PreDestroy
    public void destroy() {
        AddressFormat.clearRegistryProvider(this);
    }

    /**
     * Reloads all enabled asset-network definitions from the database.
     */
    public void refresh() {
        try {
            List<SupportedAssetNetworkEntity> enabled = enabledNetworks.get();
            Map<String, SupportedAssetNetworkEntity> nextPair = new ConcurrentHashMap<>();
            Map<String, SupportedAssetNetworkEntity> nextChain = new ConcurrentHashMap<>();
            Map<String, SupportedAssetNetworkEntity> nextCurr = new ConcurrentHashMap<>();

            for (SupportedAssetNetworkEntity entity : enabled) {
                String curr = normalize(entity.getCurrencyCode());
                String chain = normalize(entity.getBlockchainCode());
                if (!curr.isEmpty() && !chain.isEmpty()) {
                    nextPair.put(pairKey(curr, chain), entity);
                }
                if (!chain.isEmpty()) {
                    nextChain.putIfAbsent(chain, entity);
                }
                if (!curr.isEmpty()) {
                    nextCurr.putIfAbsent(curr, entity);
                }
            }

            byCurrencyAndChain.clear();
            byCurrencyAndChain.putAll(nextPair);
            byChain.clear();
            byChain.putAll(nextChain);
            byCurrency.clear();
            byCurrency.putAll(nextCurr);
            log.info("Loaded {} enabled token/network entries from database", enabled.size());
        } catch (RuntimeException ex) {
            log.warn("Unable to refresh supported_asset_networks from DB; keeping fallback rules: {}", ex.getMessage());
        }
    }

    @Override
    public Optional<String> findFormatKey(String currency, String blockchain) {
        return lookup(currency, blockchain).map(entity ->
                entity.isNativePqc() ? AddressFormat.PQC_FORMAT_KEY : entity.getAddressFormat()
        );
    }

    @Override
    public Optional<Boolean> findRequiresTag(String blockchain) {
        String chain = normalize(blockchain);
        if (chain.isEmpty()) {
            return Optional.empty();
        }
        SupportedAssetNetworkEntity match = byChain.get(chain);
        return match != null ? Optional.of(match.isRequiresTag()) : Optional.empty();
    }

    public List<SupportedAssetNetworkEntity> listEnabled() {
        return List.copyOf(byCurrencyAndChain.values());
    }

    private Optional<SupportedAssetNetworkEntity> lookup(String currency, String blockchain) {
        String curr = normalize(currency);
        String chain = normalize(blockchain);
        if (!curr.isEmpty() && !chain.isEmpty()) {
            SupportedAssetNetworkEntity exact = byCurrencyAndChain.get(pairKey(curr, chain));
            if (exact != null) {
                return Optional.of(exact);
            }
        }
        if (!chain.isEmpty()) {
            SupportedAssetNetworkEntity chainMatch = byChain.get(chain);
            if (chainMatch != null) {
                return Optional.of(chainMatch);
            }
        }
        if (!curr.isEmpty()) {
            SupportedAssetNetworkEntity currMatch = byCurrency.get(curr);
            if (currMatch != null) {
                return Optional.of(currMatch);
            }
        }
        return Optional.empty();
    }

    private static String pairKey(String curr, String chain) {
        return curr + "::" + chain;
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }
}
