package org.oenexa.marketdata.service.impl;

import jakarta.annotation.PostConstruct;
import org.oenexa.marketdata.model.*;
import org.oenexa.marketdata.service.MarketDataService;
import org.oenexa.marketdata.service.PriceFeedService;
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

    private final PriceFeedService priceFeedService;

    @Autowired(required = false)
    private SimpMessagingTemplate messagingTemplate;

    public MarketDataServiceImpl() {
        this(null, null);
    }

    @Autowired
    public MarketDataServiceImpl(@Autowired(required = false) PriceFeedService priceFeedService,
                                 @Autowired(required = false) SimpMessagingTemplate messagingTemplate) {
        this.priceFeedService = priceFeedService != null ? priceFeedService : new InstitutionalPriceFeedServiceImpl(null);
        this.messagingTemplate = messagingTemplate;
    }

    @PostConstruct
    public void init() {
        List<Ticker> initialTickers = priceFeedService.fetchAllLiveTickers();
        for (Ticker t : initialTickers) {
            tickerCache.put(t.getSymbol(), t);
        }
    }

    @Override
    public Ticker getTicker(String symbol) {
        String clean = normalizeSymbol(symbol);
        Ticker cached = tickerCache.get(clean);
        if (cached != null) {
            return cached;
        }

        return priceFeedService.fetchLiveTicker(clean).map(t -> {
            tickerCache.put(clean, t);
            return t;
        }).orElseGet(() -> {
            BigDecimal price = new BigDecimal("100.00");
            Ticker fallback = Ticker.builder()
                .symbol(clean)
                .price(price)
                .bid(price.multiply(new BigDecimal("0.9998")))
                .ask(price.multiply(new BigDecimal("1.0002")))
                .spread(price.multiply(new BigDecimal("0.0004")))
                .spreadPercent(new BigDecimal("0.04"))
                .high24h(price.multiply(new BigDecimal("1.035")))
                .low24h(price.multiply(new BigDecimal("0.965")))
                .volume24h(new BigDecimal("1000000.00"))
                .quoteVolume24h(new BigDecimal("100000000.00"))
                .change24h(new BigDecimal("1.50"))
                .change24hPercent(new BigDecimal("1.50"))
                .timestamp(Instant.now())
                .build();
            tickerCache.put(clean, fallback);
            return fallback;
        });
    }

    @Override
    public List<Ticker> getAllTickers() {
        if (tickerCache.isEmpty()) {
            init();
        }
        return new ArrayList<>(tickerCache.values());
    }

    @Override
    public OrderBookSnapshot getOrderBook(String symbol, int depth) {
        String clean = normalizeSymbol(symbol);
        int limit = Math.max(1, Math.min(depth, 50));

        OrderBookSnapshot snapshot = orderBookCache.get(clean);
        if (snapshot == null || snapshot.getBids().size() < limit) {
            snapshot = priceFeedService.fetchLiveOrderBook(clean, limit).orElseGet(() -> {
                BigDecimal price = getTicker(clean).getPrice();
                return generateFallbackOrderBook(clean, price, limit);
            });
            orderBookCache.put(clean, snapshot);
        }

        int effectiveBids = Math.min(limit, snapshot.getBids().size());
        int effectiveAsks = Math.min(limit, snapshot.getAsks().size());

        return OrderBookSnapshot.builder()
            .symbol(clean)
            .bids(snapshot.getBids().subList(0, effectiveBids))
            .asks(snapshot.getAsks().subList(0, effectiveAsks))
            .timestamp(snapshot.getTimestamp())
            .build();
    }

    @Override
    public List<Trade> getRecentTrades(String symbol, int limit) {
        String clean = normalizeSymbol(symbol);
        int count = Math.max(1, Math.min(limit, 50));

        List<Trade> trades = tradeCache.get(clean);
        if (trades == null || trades.isEmpty()) {
            trades = priceFeedService.fetchLiveTrades(clean, count);
            tradeCache.put(clean, trades);
        }

        int effectiveCount = Math.min(count, trades.size());
        return new ArrayList<>(trades.subList(0, effectiveCount));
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

    private OrderBookSnapshot generateFallbackOrderBook(String symbol, BigDecimal midPrice, int depth) {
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

    private String normalizeSymbol(String symbol) {
        if (symbol == null) return "BTC-USDT";
        String s = symbol.trim().toUpperCase().replace("/", "-").replace("_", "-");
        if (!s.contains("-") && s.endsWith("USDT")) {
            return s.substring(0, s.length() - 4) + "-USDT";
        }
        return s;
    }
}
