package org.oenexa.asset.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.asset.dto.CoinMarketStats;
import org.oenexa.common.catalog.CoinCatalog;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Enterprise Cryptocurrency Market Data Service.
 * Fetches real-time price, 24h change, high/low, and volume metrics via Binance Public 24hr API,
 * with robust institutional fallbacks and in-memory TTL caching.
 */
@Service
@Slf4j
public class CoinMarketDataServiceImpl implements CoinMarketDataService {

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private static final int MAX_CACHE_ENTRIES = 500;
    private final Map<String, CoinMarketStats> cache = Collections.synchronizedMap(
            new LinkedHashMap<>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, CoinMarketStats> eldest) {
                    return size() > MAX_CACHE_ENTRIES;
                }
            }
    );
    private volatile long lastFetchTime = 0;

    @Value("${oenexa.asset.price-cache-ttl-ms:15000}")
    private long cacheTtlMs = 15_000L;

    @Value("${oenexa.asset.binance-api-url:https://api.binance.com}")
    private String binanceApiUrl = "https://api.binance.com";

    @Value("${oenexa.asset.tracked-symbols:BTCUSDT,ETHUSDT,BNBUSDT,SOLUSDT,TRXUSDT,XRPUSDT,MATICUSDT,DOGEUSDT,ADAUSDT,AVAXUSDT,DOTUSDT,LINKUSDT,ATOMUSDT,USDCUSDT}")
    private List<String> trackedSymbols = List.of(
            "BTCUSDT", "ETHUSDT", "BNBUSDT", "SOLUSDT", "TRXUSDT", "XRPUSDT", "MATICUSDT",
            "DOGEUSDT", "ADAUSDT", "AVAXUSDT", "DOTUSDT", "LINKUSDT", "ATOMUSDT", "USDCUSDT"
    );

    // Circulating supplies loaded dynamically from unified JSON coin catalog
    private static final Map<String, BigDecimal> CIRCULATING_SUPPLIES = CoinCatalog.circulatingSuppliesMap();

    // Total supplies loaded dynamically from unified JSON coin catalog
    private static final Map<String, BigDecimal> TOTAL_SUPPLIES = CoinCatalog.totalSuppliesMap();

    // Institutional benchmark fallbacks loaded dynamically from unified JSON coin catalog
    private static final Map<String, CoinMarketStats> BENCHMARK_FALLBACKS = loadBenchmarkFallbacks();

    private static Map<String, CoinMarketStats> loadBenchmarkFallbacks() {
        Map<String, CoinMarketStats> fallbacks = new LinkedHashMap<>();
        for (CoinCatalog.CoinSpec coin : CoinCatalog.get().coins()) {
            if (coin.marketStats() != null) {
                CoinCatalog.MarketStatsSpec s = coin.marketStats();
                fallbacks.put(coin.symbol().toUpperCase(Locale.ROOT), CoinMarketStats.builder()
                        .price(s.price())
                        .change24h(s.change24h())
                        .high24h(s.high24h())
                        .low24h(s.low24h())
                        .volume24h(s.volume24h())
                        .marketCap(s.marketCap())
                        .circulatingSupply(s.circulatingSupply())
                        .totalSupply(s.totalSupply())
                        .maxSupply(s.maxSupply())
                        .build());
            }
        }
        return Map.copyOf(fallbacks);
    }

    public CoinMarketDataServiceImpl() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
        this.objectMapper = new ObjectMapper();
        this.cache.putAll(BENCHMARK_FALLBACKS);
    }

    @Override
    public CoinMarketStats getMarketStats(String symbol) {
        if (symbol == null || symbol.trim().isEmpty()) {
            return BENCHMARK_FALLBACKS.get("BTC");
        }
        String sym = symbol.trim().toUpperCase();
        refreshLivePricesIfStale();
        return cache.getOrDefault(sym, BENCHMARK_FALLBACKS.getOrDefault(sym, createDefaultStats(sym)));
    }

    @Override
    public Map<String, CoinMarketStats> getAllMarketStats() {
        refreshLivePricesIfStale();
        return Collections.unmodifiableMap(new HashMap<>(cache));
    }

    private synchronized void refreshLivePricesIfStale() {
        long now = System.currentTimeMillis();
        if (now - lastFetchTime < cacheTtlMs && !cache.isEmpty()) {
            return;
        }

        try {
            // Public Binance ticker endpoint for configured market pairs
            String symbolsParam = objectMapper.writeValueAsString(trackedSymbols);
            String url = binanceApiUrl + "/api/v3/ticker/24hr?symbols=" + java.net.URLEncoder.encode(symbolsParam, java.nio.charset.StandardCharsets.UTF_8);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(2))
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200 && response.body() != null && !response.body().isEmpty()) {
                JsonNode array = objectMapper.readTree(response.body());
                if (array.isArray()) {
                    for (JsonNode item : array) {
                        String tickerSymbol = item.path("symbol").asText();
                        if (tickerSymbol.endsWith("USDT")) {
                            String baseCoin = tickerSymbol.substring(0, tickerSymbol.length() - 4);
                            BigDecimal price = new BigDecimal(item.path("lastPrice").asText("0"));
                            BigDecimal change = new BigDecimal(item.path("priceChangePercent").asText("0"));
                            BigDecimal high = new BigDecimal(item.path("highPrice").asText("0"));
                            BigDecimal low = new BigDecimal(item.path("lowPrice").asText("0"));
                            BigDecimal volume = new BigDecimal(item.path("quoteVolume").asText("0"));

                            BigDecimal circSupply = CIRCULATING_SUPPLIES.getOrDefault(baseCoin, BigDecimal.valueOf(100_000_000));
                            BigDecimal marketCap = price.multiply(circSupply).setScale(2, RoundingMode.HALF_UP);
                            BigDecimal totalSupply = TOTAL_SUPPLIES.getOrDefault(baseCoin, circSupply);

                            CoinMarketStats stats = CoinMarketStats.builder()
                                    .price(price)
                                    .change24h(change)
                                    .high24h(high)
                                    .low24h(low)
                                    .volume24h(volume)
                                    .marketCap(marketCap)
                                    .circulatingSupply(circSupply)
                                    .totalSupply(totalSupply)
                                    .maxSupply(TOTAL_SUPPLIES.get(baseCoin))
                                    .build();

                            cache.put(baseCoin, stats);
                        }
                    }
                    // Anchored stablecoin USDT
                    cache.put("USDT", BENCHMARK_FALLBACKS.get("USDT"));
                    log.debug("Successfully refreshed live market data from Binance 24hr API");
                }
            }
        } catch (Exception e) {
            log.debug("Binance 24hr API unreachable ({}); using institutional benchmark cache", e.getMessage());
            // Benchmark fallbacks remain active in cache
        } finally {
            lastFetchTime = now;
        }
    }

    private CoinMarketStats createDefaultStats(String symbol) {
        return CoinMarketStats.builder()
                .price(BigDecimal.ONE)
                .change24h(BigDecimal.ZERO)
                .high24h(new BigDecimal("1.05"))
                .low24h(new BigDecimal("0.95"))
                .volume24h(new BigDecimal("10000000"))
                .marketCap(new BigDecimal("100000000"))
                .circulatingSupply(new BigDecimal("100000000"))
                .totalSupply(new BigDecimal("100000000"))
                .maxSupply(null)
                .build();
    }
}
