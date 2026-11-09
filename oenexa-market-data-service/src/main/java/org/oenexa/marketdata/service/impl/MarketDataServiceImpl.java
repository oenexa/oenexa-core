package org.oenexa.marketdata.service.impl;

import jakarta.annotation.PostConstruct;
import org.oenexa.marketdata.model.*;
import org.oenexa.marketdata.service.MarketDataService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class MarketDataServiceImpl implements MarketDataService {

    private final Map<String, Ticker> tickerCache = new ConcurrentHashMap<>();
    private final Map<String, OrderBookSnapshot> orderBookCache = new ConcurrentHashMap<>();
    private final Map<String, List<Trade>> tradeCache = new ConcurrentHashMap<>();

    @Autowired(required = false)
    private SimpMessagingTemplate messagingTemplate;

    private static final Map<String, BigDecimal> SEED_PRICES = Map.ofEntries(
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
        Map.entry("OEN-USDT", new BigDecimal("12.50"))
    );

    @PostConstruct
    public void init() {
        SEED_PRICES.forEach((symbol, price) -> {
            BigDecimal spread = price.multiply(new BigDecimal("0.0002")).setScale(4, RoundingMode.HALF_UP);
            BigDecimal bid = price.subtract(spread);
            BigDecimal ask = price.add(spread);
            BigDecimal change = new BigDecimal("2.45");

            Ticker ticker = Ticker.builder()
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
                .change24hPercent(change)
                .timestamp(Instant.now())
                .build();
            tickerCache.put(symbol, ticker);

            orderBookCache.put(symbol, generateOrderBook(symbol, price, 50));
            tradeCache.put(symbol, generateTrades(symbol, price, 50));
        });
    }

    @Override
    public Ticker getTicker(String symbol) {
        String clean = normalizeSymbol(symbol);
        return tickerCache.computeIfAbsent(clean, s -> {
            BigDecimal price = SEED_PRICES.getOrDefault(s, new BigDecimal("100.00"));
            return Ticker.builder()
                .symbol(s)
                .price(price)
                .bid(price.multiply(new BigDecimal("0.9998")))
                .ask(price.multiply(new BigDecimal("1.0002")))
                .timestamp(Instant.now())
                .build();
        });
    }

    @Override
    public List<Ticker> getAllTickers() {
        return new ArrayList<>(tickerCache.values());
    }

    @Override
    public OrderBookSnapshot getOrderBook(String symbol, int depth) {
        String clean = normalizeSymbol(symbol);
        OrderBookSnapshot fullSnapshot = orderBookCache.computeIfAbsent(clean, s -> {
            BigDecimal price = getTicker(s).getPrice();
            return generateOrderBook(s, price, 50);
        });

        int limit = Math.max(1, Math.min(depth, fullSnapshot.getBids().size()));
        return OrderBookSnapshot.builder()
            .symbol(clean)
            .bids(fullSnapshot.getBids().subList(0, limit))
            .asks(fullSnapshot.getAsks().subList(0, limit))
            .timestamp(fullSnapshot.getTimestamp())
            .build();
    }

    @Override
    public List<Trade> getRecentTrades(String symbol, int limit) {
        String clean = normalizeSymbol(symbol);
        List<Trade> trades = tradeCache.computeIfAbsent(clean, s -> {
            BigDecimal price = getTicker(s).getPrice();
            return generateTrades(s, price, 50);
        });
        int count = Math.max(1, Math.min(limit, trades.size()));
        return new ArrayList<>(trades.subList(0, count));
    }

    @Override
    public List<Kline> getKlines(String symbol, String interval, int limit) {
        String clean = normalizeSymbol(symbol);
        BigDecimal currentPrice = getTicker(clean).getPrice();
        int count = Math.max(1, Math.min(limit, 100));

        List<Kline> klines = new ArrayList<>();
        Instant now = Instant.now().truncatedTo(ChronoUnit.HOURS);

        for (int i = count - 1; i >= 0; i--) {
            Instant openTime = now.minus(i, ChronoUnit.HOURS);
            Instant closeTime = openTime.plus(1, ChronoUnit.HOURS).minusMillis(1);
            BigDecimal open = currentPrice.multiply(BigDecimal.valueOf(1.0 + (Math.sin(i) * 0.02))).setScale(4, RoundingMode.HALF_UP);
            BigDecimal close = currentPrice.multiply(BigDecimal.valueOf(1.0 + (Math.cos(i) * 0.02))).setScale(4, RoundingMode.HALF_UP);
            BigDecimal high = open.max(close).multiply(new BigDecimal("1.008")).setScale(4, RoundingMode.HALF_UP);
            BigDecimal low = open.min(close).multiply(new BigDecimal("0.992")).setScale(4, RoundingMode.HALF_UP);

            klines.add(Kline.builder()
                .symbol(clean)
                .interval(interval != null ? interval : "1h")
                .openTime(openTime)
                .closeTime(closeTime)
                .open(open)
                .high(high)
                .low(low)
                .close(close)
                .volume(new BigDecimal("45.2500"))
                .quoteVolume(close.multiply(new BigDecimal("45.2500")).setScale(2, RoundingMode.HALF_UP))
                .tradeCount(1240L + (i * 12))
                .build());
        }

        return klines;
    }

    @Override
    public MarketStats get24hrStats(String symbol) {
        Ticker t = getTicker(symbol);
        return MarketStats.builder()
            .symbol(t.getSymbol())
            .lastPrice(t.getPrice())
            .bidPrice(t.getBid())
            .askPrice(t.getAsk())
            .spread(t.getSpread())
            .priceChange(t.getChange24h())
            .priceChangePercent(t.getChange24hPercent())
            .highPrice(t.getHigh24h())
            .lowPrice(t.getLow24h())
            .volume(t.getVolume24h())
            .quoteVolume(t.getQuoteVolume24h())
            .openPrice(t.getPrice().subtract(t.getChange24h() != null ? t.getChange24h() : BigDecimal.ZERO))
            .count(25480L)
            .timestamp(Instant.now())
            .build();
    }

    @Override
    public List<MarketStats> getAll24hrStats() {
        List<MarketStats> list = new ArrayList<>();
        for (Ticker t : getAllTickers()) {
            list.add(get24hrStats(t.getSymbol()));
        }
        return list;
    }

    @Override
    public void updateTicker(Ticker ticker) {
        if (ticker != null && ticker.getSymbol() != null) {
            String clean = normalizeSymbol(ticker.getSymbol());
            ticker.setSymbol(clean);
            tickerCache.put(clean, ticker);
            if (messagingTemplate != null) {
                messagingTemplate.convertAndSend("/topic/ticker/" + clean, ticker);
                messagingTemplate.convertAndSend("/topic/ticker", ticker);
            }
        }
    }

    @Override
    public void updateOrderBook(OrderBookSnapshot orderBook) {
        if (orderBook != null && orderBook.getSymbol() != null) {
            String clean = normalizeSymbol(orderBook.getSymbol());
            orderBook.setSymbol(clean);
            orderBookCache.put(clean, orderBook);
            if (messagingTemplate != null) {
                messagingTemplate.convertAndSend("/topic/orderbook/" + clean, orderBook);
            }
        }
    }

    private OrderBookSnapshot generateOrderBook(String symbol, BigDecimal midPrice, int depth) {
        List<PriceLevel> bids = new ArrayList<>();
        List<PriceLevel> asks = new ArrayList<>();

        for (int i = 1; i <= depth; i++) {
            BigDecimal bidDelta = midPrice.multiply(BigDecimal.valueOf(i * 0.0002)).setScale(4, RoundingMode.HALF_UP);
            BigDecimal askDelta = midPrice.multiply(BigDecimal.valueOf(i * 0.0002)).setScale(4, RoundingMode.HALF_UP);

            BigDecimal bidPrice = midPrice.subtract(bidDelta);
            BigDecimal askPrice = midPrice.add(askDelta);

            BigDecimal bidQty = BigDecimal.valueOf(0.5 + (i * 0.15)).setScale(4, RoundingMode.HALF_UP);
            BigDecimal askQty = BigDecimal.valueOf(0.5 + (i * 0.15)).setScale(4, RoundingMode.HALF_UP);

            bids.add(new PriceLevel(bidPrice, bidQty));
            asks.add(new PriceLevel(askPrice, askQty));
        }

        return OrderBookSnapshot.builder()
            .symbol(symbol)
            .bids(bids)
            .asks(asks)
            .timestamp(Instant.now())
            .build();
    }

    private List<Trade> generateTrades(String symbol, BigDecimal midPrice, int count) {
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

    private String normalizeSymbol(String symbol) {
        if (symbol == null) return "BTC-USDT";
        String s = symbol.trim().toUpperCase().replace("/", "-").replace("_", "-");
        if (!s.contains("-") && s.endsWith("USDT")) {
            return s.substring(0, s.length() - 4) + "-USDT";
        }
        return s;
    }
}
