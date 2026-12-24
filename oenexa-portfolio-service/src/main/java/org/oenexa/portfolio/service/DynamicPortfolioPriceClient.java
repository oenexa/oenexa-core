package org.oenexa.portfolio.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dynamic portfolio valuation price client resolving live prices from
 * {@code oenexa-market-data-service} with configurable TTL caching.
 */
@Service
public class DynamicPortfolioPriceClient {

    private final String marketDataBaseUrl;
    private final long cacheTtlMs;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final Map<String, CachedPrice> priceCache = new ConcurrentHashMap<>();

    private record CachedPrice(BigDecimal price, long cachedAtMs) {
        boolean isExpired(long ttlMs) {
            return System.currentTimeMillis() - cachedAtMs > ttlMs;
        }
    }

    @Autowired
    public DynamicPortfolioPriceClient(
            @Value("${oenexa.services.market-data.url:http://localhost:8099}") String marketDataBaseUrl,
            @Value("${oenexa.portfolio.price-cache-ttl-ms:5000}") long cacheTtlMs
    ) {
        this(marketDataBaseUrl, cacheTtlMs, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build(), new ObjectMapper());
    }

    public DynamicPortfolioPriceClient(String marketDataBaseUrl, long cacheTtlMs, HttpClient httpClient, ObjectMapper objectMapper) {
        this.marketDataBaseUrl = marketDataBaseUrl.replaceAll("/+$", "");
        this.cacheTtlMs = cacheTtlMs;
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    public BigDecimal resolveUsdPrice(String symbol, BigDecimal fallbackPrice) {
        if (symbol == null || symbol.isBlank()) {
            return fallbackPrice != null ? fallbackPrice : BigDecimal.ZERO;
        }
        String clean = symbol.trim().toUpperCase();
        if ("USDT".equals(clean) || "USDC".equals(clean) || "USD".equals(clean)) {
            return BigDecimal.ONE;
        }
        String pair = clean.contains("-") ? clean : clean + "-USDT";

        CachedPrice cached = priceCache.get(pair);
        if (cached != null && !cached.isExpired(cacheTtlMs)) {
            return cached.price();
        }

        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(marketDataBaseUrl + "/api/v1/market/ticker?symbol=" + pair))
                    .timeout(Duration.ofSeconds(2))
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200 && resp.body() != null) {
                JsonNode root = objectMapper.readTree(resp.body());
                if (root.has("price")) {
                    BigDecimal live = new BigDecimal(root.get("price").asText());
                    if (live.compareTo(BigDecimal.ZERO) > 0) {
                        priceCache.put(pair, new CachedPrice(live, System.currentTimeMillis()));
                        return live;
                    }
                }
            }
        } catch (Exception ignored) {
            // Fall through to stale cache or fallback price
        }

        if (cached != null) {
            return cached.price();
        }
        return fallbackPrice != null ? fallbackPrice : BigDecimal.ZERO;
    }
}
