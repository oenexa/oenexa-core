package org.oenexa.marketdata.service.impl;

import org.oenexa.marketdata.model.OrderBookSnapshot;
import org.oenexa.marketdata.model.PriceLevel;
import org.oenexa.marketdata.model.Ticker;
import org.oenexa.marketdata.model.Trade;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Shared symbol normalization, bounded cache construction, and resilient fallback book generation.
 */
final class SyntheticMarketDataGenerator {

    static final int MAX_CACHE_SYMBOLS = 256;

    static final List<String> DEFAULT_SYMBOLS = List.of(
            "BTC-USDT", "ETH-USDT", "SOL-USDT", "BNB-USDT", "XRP-USDT",
            "DOGE-USDT", "ADA-USDT", "AVAX-USDT", "DOT-USDT", "LINK-USDT",
            "ATOM-USDT", "TRX-USDT", "MATIC-USDT", "USDC-USDT", "ONXC-USDT"
    );

    static final Map<String, BigDecimal> FALLBACK_PRICES = Map.ofEntries(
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

    private SyntheticMarketDataGenerator() {
    }

    static <V> Map<String, V> newBoundedSymbolCache() {
        return Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<String, V> eldest) {
                return size() > MAX_CACHE_SYMBOLS;
            }
        });
    }

    static String normalizeSymbol(String symbol) {
        if (symbol == null) {
            return "BTC-USDT";
        }
        String s = symbol.trim().toUpperCase(Locale.ROOT).replace("/", "-").replace("_", "-");
        if (!s.contains("-") && s.endsWith("USDT")) {
            return s.substring(0, s.length() - 4) + "-USDT";
        }
        return s;
    }

    static Ticker generateFallbackTicker(String symbol) {
        BigDecimal price = FALLBACK_PRICES.getOrDefault(symbol, new BigDecimal("100.00"));
        BigDecimal spread = price.multiply(new BigDecimal("0.0002")).setScale(4, RoundingMode.HALF_UP);
        BigDecimal bid = price.subtract(spread);
        BigDecimal ask = price.add(spread);

        return Ticker.builder()
                .symbol(symbol)
                .price(price)
                .bid(bid)
                .ask(ask)
                .spread(spread.multiply(BigDecimal.valueOf(2)))
                .spreadPercent(new BigDecimal("0.04"))
                .high24h(price.multiply(new BigDecimal("1.035")).setScale(4, RoundingMode.HALF_UP))
                .low24h(price.multiply(new BigDecimal("0.965")).setScale(4, RoundingMode.HALF_UP))
                .volume24h(new BigDecimal("14500000.00"))
                .quoteVolume24h(new BigDecimal("850000000.00"))
                .change24h(price.multiply(new BigDecimal("0.0245")).setScale(4, RoundingMode.HALF_UP))
                .change24hPercent(new BigDecimal("2.45"))
                .timestamp(Instant.now())
                .build();
    }

    static OrderBookSnapshot generateDynamicOrderBook(String symbol, BigDecimal midPrice, int depth) {
        List<PriceLevel> bids = new ArrayList<>();
        List<PriceLevel> asks = new ArrayList<>();

        for (int i = 1; i <= depth; i++) {
            BigDecimal delta = midPrice.multiply(BigDecimal.valueOf(i * 0.0002)).setScale(4, RoundingMode.HALF_UP);
            BigDecimal qty = BigDecimal.valueOf(0.5 + (i * 0.15)).setScale(4, RoundingMode.HALF_UP);
            bids.add(new PriceLevel(midPrice.subtract(delta), qty));
            asks.add(new PriceLevel(midPrice.add(delta), qty));
        }

        return OrderBookSnapshot.builder()
                .symbol(symbol)
                .bids(bids)
                .asks(asks)
                .timestamp(Instant.now())
                .build();
    }

    static List<Trade> generateDynamicTrades(String symbol, BigDecimal midPrice, int count) {
        List<Trade> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(Trade.builder()
                    .tradeId("TRD-" + symbol.replace("-", "") + "-" + (1000 + i))
                    .symbol(symbol)
                    .price(midPrice.add(BigDecimal.valueOf((i % 5 - 2) * 0.15)))
                    .quantity(BigDecimal.valueOf(0.1 + (i * 0.05)).setScale(4, RoundingMode.HALF_UP))
                    .side(i % 2 == 0 ? "BUY" : "SELL")
                    .timestamp(Instant.now().minusSeconds(i * 10L))
                    .build());
        }
        return list;
    }
}
