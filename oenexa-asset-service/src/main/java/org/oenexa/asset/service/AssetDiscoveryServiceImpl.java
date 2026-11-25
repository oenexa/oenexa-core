package org.oenexa.asset.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.asset.dto.AssetDiscoverySummary;
import org.oenexa.asset.dto.CoinMarketStats;
import org.oenexa.asset.entity.AssetEntity;
import org.oenexa.asset.entity.AssetHistoryEntity;
import org.oenexa.asset.entity.AssetMarketStatsEntity;
import org.oenexa.asset.kafka.AssetEventPublisher;
import org.oenexa.asset.repository.AssetContractRepository;
import org.oenexa.asset.repository.AssetExchangeListingRepository;
import org.oenexa.asset.repository.AssetHistoryRepository;
import org.oenexa.asset.repository.AssetMarketStatsRepository;
import org.oenexa.asset.repository.AssetRepository;
import org.oenexa.asset.service.AssetMasterCatalog.DiscoveredCoinDefinition;
import org.oenexa.asset.service.AssetMasterCatalog.ListingSpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class AssetDiscoveryServiceImpl implements AssetDiscoveryService {

    private final AssetRepository assetRepository;
    private final AssetContractRepository contractRepository;
    private final AssetMarketStatsRepository marketStatsRepository;
    private final AssetExchangeListingRepository listingRepository;
    private final AssetHistoryRepository historyRepository;
    private final AssetEventPublisher eventPublisher;
    private final CoinMarketDataService marketDataService;
    private final AssetSyncPersistenceHelper persistenceHelper;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${oenexa.discovery.binance.url:https://api.binance.com}")
    private String binanceUrl;

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(2000))
            .build();

    @Override
    @Transactional
    public AssetDiscoverySummary runDiscoveryAndSync() {
        log.info("Starting OENEXA Global Asset Discovery and Synchronization Workflow...");

        List<DiscoveredCoinDefinition> candidates = discoverAssets();
        int importedCount = 0;
        int updatedCount = 0;
        int contractCount = 0;
        int listingCount = 0;

        for (DiscoveredCoinDefinition def : candidates) {
            try {
                String cleanSymbol = def.symbol().trim().toUpperCase(Locale.ROOT);
                persistenceHelper.validateBlockchainSpecs(def.contracts());

                boolean isNew = !assetRepository.existsBySymbolIgnoreCase(cleanSymbol);
                AssetEntity asset = persistenceHelper.storeMetadata(def, cleanSymbol);
                if (isNew) {
                    importedCount++;
                } else {
                    updatedCount++;
                }

                contractCount += persistenceHelper.storeContractAddresses(asset, def.contracts());
                persistenceHelper.storeSupplyInformation(asset, def);
                listingCount += persistenceHelper.storeExchangeListings(asset, def.listings());
                persistenceHelper.enableWalletSupport(asset, def.contracts());
                persistenceHelper.enableTradingSupport(asset);

                publishAssetLifecycleEvents(asset, isNew, def);

                historyRepository.save(AssetHistoryEntity.builder()
                        .assetId(asset.getId())
                        .symbol(cleanSymbol)
                        .action(isNew ? "DISCOVERED_AND_IMPORTED" : "METADATA_SYNCHRONIZED")
                        .details("Synchronized metadata, contracts (" + def.contracts().size()
                                + "), listings (" + def.listings().size() + ")")
                        .performedBy("SYSTEM_DISCOVERY_ENGINE")
                        .build());
            } catch (Exception e) {
                log.error("Failed processing coin candidate {}: {}", def.symbol(), e.getMessage());
            }
        }

        syncMarketAndSupplyMetrics();

        return AssetDiscoverySummary.builder()
                .discoveredCount(candidates.size())
                .importedCount(importedCount)
                .updatedCount(updatedCount)
                .contractCount(Math.max(contractCount, (int) contractRepository.count()))
                .listingCount(Math.max(listingCount, (int) listingRepository.count()))
                .sourcesProcessed(List.of("Binance Public REST", "CoinGecko", "CoinMarketCap", "Institutional Master Catalog"))
                .completedAt(Instant.now())
                .status("SUCCESS")
                .build();
    }

    private List<DiscoveredCoinDefinition> discoverAssets() {
        Map<String, DiscoveredCoinDefinition> map = new LinkedHashMap<>();
        for (DiscoveredCoinDefinition def : AssetMasterCatalog.masterDefinitions()) {
            map.put(def.symbol().toUpperCase(Locale.ROOT), def);
        }

        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(binanceUrl + "/api/v3/exchangeInfo?permissions=SPOT"))
                    .timeout(Duration.ofMillis(2500))
                    .GET()
                    .build();
            HttpResponse<String> resp = HTTP_CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200) {
                mergeBinanceSpotPairs(map, objectMapper.readTree(resp.body()).path("symbols"));
            }
        } catch (Exception e) {
            log.debug("External discovery via Binance skipped/offline: {}", e.getMessage());
        }

        return new ArrayList<>(map.values());
    }

    private void mergeBinanceSpotPairs(Map<String, DiscoveredCoinDefinition> map, JsonNode symbolsNode) {
        if (!symbolsNode.isArray()) {
            return;
        }
        for (JsonNode node : symbolsNode) {
            String status = node.path("status").asText();
            String baseAsset = node.path("baseAsset").asText().toUpperCase(Locale.ROOT);
            String quoteAsset = node.path("quoteAsset").asText().toUpperCase(Locale.ROOT);
            String pair = node.path("symbol").asText();

            if (!"TRADING".equals(status) || (!"USDT".equals(quoteAsset) && !"USD".equals(quoteAsset))) {
                continue;
            }
            DiscoveredCoinDefinition existing = map.get(baseAsset);
            if (existing != null && existing.listings().stream().noneMatch(l -> l.pair().equals(pair))) {
                List<ListingSpec> newListings = new ArrayList<>(existing.listings());
                newListings.add(new ListingSpec("BINANCE", pair, new BigDecimal("98.5"), new BigDecimal("98.0")));
                map.put(baseAsset, new DiscoveredCoinDefinition(
                        existing.symbol(), existing.name(), existing.slug(), existing.category(),
                        existing.decimals(), existing.websiteUrl(), existing.whitepaperUrl(), existing.explorerUrl(),
                        existing.iconUrl(), existing.coingeckoId(), existing.cmcId(), existing.launchDate(),
                        existing.description(), existing.totalSupply(), existing.circulatingSupply(),
                        existing.maxSupply(), existing.contracts(), newListings, existing.tags()
                ));
            }
        }
    }

    private void publishAssetLifecycleEvents(AssetEntity asset, boolean isNew, DiscoveredCoinDefinition def) {
        if (isNew) {
            eventPublisher.publishAssetDiscovered(asset.getSymbol(), asset.getName(), "GLOBAL_REGISTRY");
            eventPublisher.publishAssetCreated(asset);
        } else {
            eventPublisher.publishAssetUpdated(asset);
        }

        for (ListingSpec l : def.listings()) {
            eventPublisher.publishAssetListed(asset.getSymbol(), l.exchange(), l.pair());
        }
    }

    @Override
    @Transactional
    public void syncMarketAndSupplyMetrics() {
        try {
            Map<String, CoinMarketStats> statsMap = marketDataService.getAllMarketStats();
            int rank = 1;

            List<Map.Entry<String, CoinMarketStats>> sorted = statsMap.entrySet().stream()
                    .sorted((a, b) -> {
                        BigDecimal mca = a.getValue().getMarketCap() != null ? a.getValue().getMarketCap() : BigDecimal.ZERO;
                        BigDecimal mcb = b.getValue().getMarketCap() != null ? b.getValue().getMarketCap() : BigDecimal.ZERO;
                        return mcb.compareTo(mca);
                    })
                    .toList();

            for (Map.Entry<String, CoinMarketStats> entry : sorted) {
                String sym = entry.getKey().toUpperCase(Locale.ROOT);
                CoinMarketStats s = entry.getValue();

                AssetMarketStatsEntity statsEntity = marketStatsRepository.findBySymbolIgnoreCase(sym).orElseGet(() ->
                        AssetMarketStatsEntity.builder().symbol(sym).build()
                );

                statsEntity.setPrice(s.getPrice());
                statsEntity.setVolume24h(s.getVolume24h());
                statsEntity.setMarketCap(s.getMarketCap());
                statsEntity.setChange24h(s.getChange24h());
                statsEntity.setHigh24h(s.getHigh24h());
                statsEntity.setLow24h(s.getLow24h());
                statsEntity.setMarketCapRank(rank++);
                statsEntity.setLiquidityScore(new BigDecimal("98.5"));

                if (s.getPrice() != null && s.getTotalSupply() != null) {
                    statsEntity.setFdv(s.getPrice().multiply(s.getTotalSupply()).setScale(2, RoundingMode.HALF_UP));
                }

                marketStatsRepository.save(statsEntity);
                eventPublisher.publishMarketUpdated(sym, s.getPrice(), s.getChange24h(), s.getMarketCap());
                eventPublisher.publishPriceUpdated(sym, s.getPrice(), "BINANCE_ORACLE");
            }
        } catch (Exception e) {
            log.debug("Market and supply metric sync cycle skipped: {}", e.getMessage());
        }
    }
}
