package org.oenexa.marketdata.service.impl;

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
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Multi-venue dynamic price oracle failover service.
 * Attempts ordered live venue lookups (primary -> secondary -> tertiary) before
 * falling back, removing single-exchange dependency in market-data discovery.
 */
@Service
public class MultiVenueOracleFailoverService {

    public record OraclePriceQuote(
            String venue,
            String symbol,
            BigDecimal price,
            Instant fetchedAt
    ) {}

    private final List<String> venueEndpoints;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    @Autowired
    public MultiVenueOracleFailoverService(
            @Value("${oenexa.marketdata.oracle.endpoints:https://api.binance.com/api/v3/ticker/price?symbol={PAIR},https://api.bitget.com/api/v2/spot/market/tickers?symbol={PAIR}}") List<String> venueEndpoints
    ) {
        this(venueEndpoints, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build(), new ObjectMapper());
    }

    public MultiVenueOracleFailoverService(List<String> venueEndpoints, HttpClient httpClient, ObjectMapper objectMapper) {
        this.venueEndpoints = venueEndpoints != null ? List.copyOf(venueEndpoints) : List.of();
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    public Optional<OraclePriceQuote> resolveLivePriceWithFailover(String symbol) {
        if (symbol == null || symbol.isBlank()) {
            return Optional.empty();
        }
        String cleanPair = symbol.trim().toUpperCase().replace("-", "").replace("/", "");
        for (String template : venueEndpoints) {
            if (template == null || template.isBlank()) {
                continue;
            }
            String resolvedUrl = template.trim().replace("{PAIR}", cleanPair);
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(resolvedUrl))
                        .timeout(Duration.ofSeconds(2))
                        .GET()
                        .build();
                HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 200 && resp.body() != null) {
                    BigDecimal parsed = extractPrice(objectMapper.readTree(resp.body()));
                    if (parsed != null && parsed.compareTo(BigDecimal.ZERO) > 0) {
                        URI uri = URI.create(resolvedUrl);
                        return Optional.of(new OraclePriceQuote(uri.getHost(), symbol.trim().toUpperCase(), parsed, Instant.now()));
                    }
                }
            } catch (Exception ignored) {
                // Fail over to next venue in priority list
            }
        }
        return Optional.empty();
    }

    private static BigDecimal extractPrice(JsonNode root) {
        if (root == null) {
            return null;
        }
        if (root.has("price")) {
            return new BigDecimal(root.get("price").asText());
        }
        JsonNode data = root.path("data");
        if (data.isArray() && !data.isEmpty() && data.get(0).has("lastPr")) {
            return new BigDecimal(data.get(0).get("lastPr").asText());
        }
        return null;
    }
}
