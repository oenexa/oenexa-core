package org.oenexa.asset.service;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dynamic runtime asset listing and delisting registry allowing administrators
 * to manage supported trading/custody assets without service redeployment.
 */
@Service
public class DynamicAssetListingService {

    public record ListedAsset(
            String symbol,
            String name,
            int decimals,
            BigDecimal circulatingSupply,
            boolean active,
            Instant updatedAt
    ) {}

    private final Map<String, ListedAsset> registry = new ConcurrentHashMap<>();

    public ListedAsset listAsset(String symbol, String name, int decimals, BigDecimal circulatingSupply) {
        if (symbol == null || symbol.isBlank() || name == null || name.isBlank()) {
            throw new IllegalArgumentException("symbol and name are required");
        }
        if (decimals < 0 || decimals > 18) {
            throw new IllegalArgumentException("decimals must be between 0 and 18");
        }
        if (circulatingSupply == null || circulatingSupply.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("circulatingSupply must be non-negative");
        }
        String sym = symbol.trim().toUpperCase();
        ListedAsset asset = new ListedAsset(sym, name.trim(), decimals, circulatingSupply, true, Instant.now());
        registry.put(sym, asset);
        return asset;
    }

    public ListedAsset delistAsset(String symbol) {
        if (symbol == null || symbol.isBlank()) {
            throw new IllegalArgumentException("symbol is required");
        }
        String sym = symbol.trim().toUpperCase();
        ListedAsset existing = registry.get(sym);
        if (existing == null) {
            throw new IllegalArgumentException("Asset not listed: " + sym);
        }
        ListedAsset delisted = new ListedAsset(
                existing.symbol(), existing.name(), existing.decimals(), existing.circulatingSupply(), false, Instant.now()
        );
        registry.put(sym, delisted);
        return delisted;
    }

    public List<ListedAsset> getActiveAssets() {
        return registry.values().stream()
                .filter(ListedAsset::active)
                .sorted(Comparator.comparing(ListedAsset::symbol))
                .toList();
    }
}
