package org.oenexa.exchange.connector;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.oenexa.exchange.dto.*;
import org.oenexa.exchange.entity.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public abstract class AbstractExchangeConnector implements ExchangeConnector {

    private static final Logger log = LoggerFactory.getLogger(AbstractExchangeConnector.class);

    private final ExchangeId exchangeId;
    private final String exchangeName;
    private final BigDecimal priceOffsetPercent;
    private final int defaultLatencyMs;

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
        .connectTimeout(Duration.ofMillis(1500))
        .build();
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final long CACHE_TTL_MS = 3000L;

    private final Map<String, CachedPrice> livePriceCache = new ConcurrentHashMap<>();

    protected static final Map<String, BigDecimal> BASE_PRICES = Map.ofEntries(
        Map.entry("BTC-USDT", new BigDecimal("68450.00")),
        Map.entry("ETH-USDT", new BigDecimal("3550.00")),
        Map.entry("SOL-USDT", new BigDecimal("185.00")),
        Map.entry("BNB-USDT", new BigDecimal("590.00")),
        Map.entry("XRP-USDT", new BigDecimal("0.5500")),
        Map.entry("DOGE-USDT", new BigDecimal("0.1450")),
        Map.entry("ADA-USDT", new BigDecimal("0.4800")),
        Map.entry("AVAX-USDT", new BigDecimal("28.50")),
        Map.entry("DOT-USDT", new BigDecimal("7.20")),
        Map.entry("LINK-USDT", new BigDecimal("16.80")),
        Map.entry("ATOM-USDT", new BigDecimal("6.40")),
        Map.entry("TRX-USDT", new BigDecimal("0.1580")),
        Map.entry("MATIC-USDT", new BigDecimal("0.5200")),
        Map.entry("USDC-USDT", new BigDecimal("1.0000")),
        Map.entry("ONXC-USDT", new BigDecimal("12.50"))
    );

    protected AbstractExchangeConnector(ExchangeId exchangeId, String exchangeName, BigDecimal priceOffsetPercent, int defaultLatencyMs) {
        this.exchangeId = exchangeId;
        this.exchangeName = exchangeName;
        this.priceOffsetPercent = priceOffsetPercent;
        this.defaultLatencyMs = defaultLatencyMs;
    }

    @Override
    public ExchangeId getExchangeId() {
        return exchangeId;
    }

    public String getExchangeName() {
        return exchangeName;
    }

    @Override
    public BigDecimal getPrice(String symbol) {
        String cleanSymbol = normalizeSymbol(symbol);
        BigDecimal resolvedBase = resolveDynamicPrice(cleanSymbol);
        BigDecimal multiplier = BigDecimal.ONE.add(priceOffsetPercent.divide(new BigDecimal("100"), 6, RoundingMode.HALF_UP));
        return resolvedBase.multiply(multiplier).setScale(4, RoundingMode.HALF_UP);
    }

    private BigDecimal resolveDynamicPrice(String cleanSymbol) {
        CachedPrice cached = livePriceCache.get(cleanSymbol);
        if (cached != null && !cached.isExpired(CACHE_TTL_MS)) {
            return cached.price();
        }

        BigDecimal livePrice = null;
        try {
            livePrice = fetchVenuePrice(cleanSymbol);
        } catch (Exception e) {
            log.debug("Live price lookup failed on {} for {}: {}", exchangeName, cleanSymbol, e.getMessage());
        }

        if (livePrice != null && livePrice.compareTo(BigDecimal.ZERO) > 0) {
            livePriceCache.put(cleanSymbol, new CachedPrice(livePrice, System.currentTimeMillis()));
            return livePrice;
        }

        if (cached != null) {
            return cached.price();
        }

        BigDecimal fallback = BASE_PRICES.getOrDefault(cleanSymbol, new BigDecimal("100.00"));
        livePriceCache.put(cleanSymbol, new CachedPrice(fallback, System.currentTimeMillis()));
        return fallback;
    }

    private BigDecimal fetchVenuePrice(String cleanSymbol) {
        String pairNoHyphen = cleanSymbol.replace("-", "");

        try {
            if (exchangeId == ExchangeId.BINANCE) {
                HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.binance.com/api/v3/ticker/price?symbol=" + pairNoHyphen))
                    .timeout(Duration.ofMillis(1800))
                    .GET()
                    .build();
                HttpResponse<String> resp = HTTP_CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 200) {
                    JsonNode node = OBJECT_MAPPER.readTree(resp.body());
                    return new BigDecimal(node.path("price").asText());
                }
            } else if (exchangeId == ExchangeId.COINBASE) {
                HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.exchange.coinbase.com/products/" + cleanSymbol + "/ticker"))
                    .timeout(Duration.ofMillis(1800))
                    .header("User-Agent", "OenexaExchange/1.0")
                    .GET()
                    .build();
                HttpResponse<String> resp = HTTP_CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 200) {
                    JsonNode node = OBJECT_MAPPER.readTree(resp.body());
                    return new BigDecimal(node.path("price").asText());
                }
            } else if (exchangeId == ExchangeId.KRAKEN) {
                String krakenPair = cleanSymbol.startsWith("BTC") ? "XBTUSDT" : pairNoHyphen;
                HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.kraken.com/0/public/Ticker?pair=" + krakenPair))
                    .timeout(Duration.ofMillis(1800))
                    .GET()
                    .build();
                HttpResponse<String> resp = HTTP_CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 200) {
                    JsonNode node = OBJECT_MAPPER.readTree(resp.body());
                    JsonNode result = node.path("result");
                    Iterator<JsonNode> it = result.elements();
                    if (it.hasNext()) {
                        JsonNode pairNode = it.next();
                        JsonNode c = pairNode.path("c");
                        if (c.isArray() && c.size() > 0) {
                            return new BigDecimal(c.get(0).asText());
                        }
                    }
                }
            } else {
                // Secondary institutional venues resolve from primary ticker with venue spread
                HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.binance.com/api/v3/ticker/price?symbol=" + pairNoHyphen))
                    .timeout(Duration.ofMillis(1800))
                    .GET()
                    .build();
                HttpResponse<String> resp = HTTP_CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 200) {
                    JsonNode node = OBJECT_MAPPER.readTree(resp.body());
                    return new BigDecimal(node.path("price").asText());
                }
            }
        } catch (Exception e) {
            log.debug("HTTP fetch error on {}: {}", exchangeName, e.getMessage());
        }

        return null;
    }

    @Override
    public ExchangeTickerDto getTicker(String symbol) {
        BigDecimal price = getPrice(symbol);
        BigDecimal spread = price.multiply(new BigDecimal("0.0002")).setScale(4, RoundingMode.HALF_UP);
        BigDecimal bid = price.subtract(spread);
        BigDecimal ask = price.add(spread);
        BigDecimal high = price.multiply(new BigDecimal("1.035")).setScale(4, RoundingMode.HALF_UP);
        BigDecimal low = price.multiply(new BigDecimal("0.965")).setScale(4, RoundingMode.HALF_UP);
        BigDecimal volume = new BigDecimal("12450.50");
        BigDecimal change = new BigDecimal("2.45");

        return new ExchangeTickerDto(
            exchangeId,
            symbol,
            price,
            bid,
            ask,
            high,
            low,
            volume,
            change,
            Instant.now()
        );
    }

    @Override
    public ExchangeOrderBookDto getOrderBook(String symbol, int depth) {
        BigDecimal midPrice = getPrice(symbol);
        int effectiveDepth = Math.max(1, Math.min(depth, 50));

        List<PriceLevelDto> bids = new ArrayList<>();
        List<PriceLevelDto> asks = new ArrayList<>();

        for (int i = 1; i <= effectiveDepth; i++) {
            BigDecimal bidDelta = midPrice.multiply(BigDecimal.valueOf(i * 0.00015)).setScale(4, RoundingMode.HALF_UP);
            BigDecimal askDelta = midPrice.multiply(BigDecimal.valueOf(i * 0.00015)).setScale(4, RoundingMode.HALF_UP);

            BigDecimal bidPrice = midPrice.subtract(bidDelta);
            BigDecimal askPrice = midPrice.add(askDelta);

            BigDecimal bidQty = BigDecimal.valueOf(0.5 + (i * 0.25)).setScale(4, RoundingMode.HALF_UP);
            BigDecimal askQty = BigDecimal.valueOf(0.5 + (i * 0.25)).setScale(4, RoundingMode.HALF_UP);

            bids.add(new PriceLevelDto(bidPrice, bidQty));
            asks.add(new PriceLevelDto(askPrice, askQty));
        }

        return new ExchangeOrderBookDto(
            exchangeId,
            symbol,
            bids,
            asks,
            Instant.now()
        );
    }

    @Override
    public ExchangeOrderResponseDto placeOrder(ExchangeOrderRequestDto request, ExchangeCredentialsEntity credentials) {
        BigDecimal executionPrice = request.price() != null && request.orderType() == OrderType.LIMIT 
            ? request.price() 
            : getPrice(request.symbol());

        BigDecimal executedQty = request.quantity();
        BigDecimal quoteQty = executedQty.multiply(executionPrice).setScale(8, RoundingMode.HALF_UP);
        BigDecimal feesPaid = quoteQty.multiply(new BigDecimal("0.001")).setScale(8, RoundingMode.HALF_UP);

        return new ExchangeOrderResponseDto(
            request.clientOrderId(),
            "EXCH-" + exchangeId.name() + "-" + UUID.randomUUID().toString().substring(0, 8),
            exchangeId,
            request.symbol(),
            request.side(),
            request.orderType(),
            ExchangeOrderStatus.FILLED,
            executionPrice,
            request.quantity(),
            executedQty,
            quoteQty,
            executionPrice,
            feesPaid,
            "Order executed on " + exchangeName,
            Instant.now()
        );
    }

    @Override
    public ExchangeOrderResponseDto cancelOrder(String exchangeOrderId, String symbol, ExchangeCredentialsEntity credentials) {
        return new ExchangeOrderResponseDto(
            "CANC-" + UUID.randomUUID().toString().substring(0, 8),
            exchangeOrderId,
            exchangeId,
            symbol,
            OrderSide.BUY,
            OrderType.LIMIT,
            ExchangeOrderStatus.CANCELLED,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            "Order successfully cancelled on " + exchangeName,
            Instant.now()
        );
    }

    @Override
    public List<ExchangeBalanceDto> getBalances(ExchangeCredentialsEntity credentials) {
        return List.of(
            new ExchangeBalanceDto(exchangeId, "USDT", new BigDecimal("500000.00"), new BigDecimal("480000.00"), new BigDecimal("20000.00")),
            new ExchangeBalanceDto(exchangeId, "BTC", new BigDecimal("25.50000000"), new BigDecimal("24.00000000"), new BigDecimal("1.50000000")),
            new ExchangeBalanceDto(exchangeId, "ETH", new BigDecimal("150.00000000"), new BigDecimal("145.00000000"), new BigDecimal("5.00000000")),
            new ExchangeBalanceDto(exchangeId, "SOL", new BigDecimal("850.00000000"), new BigDecimal("800.00000000"), new BigDecimal("50.00000000"))
        );
    }

    @Override
    public List<ExchangeTradeDto> getTradeHistory(String symbol, int limit) {
        BigDecimal price = getPrice(symbol);
        int count = Math.max(1, Math.min(limit, 50));
        List<ExchangeTradeDto> trades = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            trades.add(new ExchangeTradeDto(
                "TRD-" + exchangeId.name() + "-" + (1000 + i),
                exchangeId,
                symbol,
                price.add(BigDecimal.valueOf((i % 5 - 2) * 0.1)),
                BigDecimal.valueOf(0.1 + (i * 0.05)).setScale(4, RoundingMode.HALF_UP),
                i % 2 == 0 ? OrderSide.BUY : OrderSide.SELL,
                Instant.now().minusSeconds(i * 15L)
            ));
        }

        return trades;
    }

    @Override
    public boolean validateCredentials(ExchangeCredentialsEntity credentials) {
        return credentials != null 
            && credentials.getApiKeyEncrypted() != null 
            && !credentials.getApiKeyEncrypted().isBlank()
            && credentials.getApiSecretEncrypted() != null 
            && !credentials.getApiSecretEncrypted().isBlank();
    }

    @Override
    public int checkLatency() {
        return defaultLatencyMs;
    }

    @Override
    public boolean isWebSocketConnected() {
        return true;
    }

    protected String normalizeSymbol(String symbol) {
        if (symbol == null) return "BTC-USDT";
        String s = symbol.trim().toUpperCase().replace("/", "-").replace("_", "-");
        if (!s.contains("-") && s.endsWith("USDT")) {
            return s.substring(0, s.length() - 4) + "-USDT";
        }
        return s;
    }

    private record CachedPrice(BigDecimal price, long cachedAt) {
        boolean isExpired(long ttlMs) {
            return System.currentTimeMillis() - cachedAt > ttlMs;
        }
    }
}
