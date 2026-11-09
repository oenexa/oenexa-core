package org.oenexa.marketdata.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.marketdata.model.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MarketDataServiceImplTest {

    private MarketDataServiceImpl marketDataService;

    @BeforeEach
    void setUp() {
        marketDataService = new MarketDataServiceImpl();
        marketDataService.init();
    }

    @Test
    @DisplayName("Given initialized service, When querying tickers, Then return multi-coin tickers with valid prices")
    void testGetTicker() {
        Ticker btc = marketDataService.getTicker("BTC-USDT");
        assertNotNull(btc);
        assertEquals("BTC-USDT", btc.getSymbol());
        assertNotNull(btc.getPrice());
        assertTrue(btc.getPrice().compareTo(BigDecimal.ZERO) > 0, "BTC price must be positive");
        assertTrue(btc.getAsk().compareTo(btc.getBid()) > 0);

        List<Ticker> all = marketDataService.getAllTickers();
        assertTrue(all.size() >= 14);
    }

    @Test
    @DisplayName("Given orderbook query, When depth is requested, Then return valid L2 orderbook snapshot")
    void testGetOrderBook() {
        OrderBookSnapshot ob = marketDataService.getOrderBook("ETH-USDT", 25);
        assertNotNull(ob);
        assertEquals("ETH-USDT", ob.getSymbol());
        assertEquals(25, ob.getBids().size());
        assertEquals(25, ob.getAsks().size());
        assertTrue(ob.getBids().get(0).price().compareTo(ob.getAsks().get(0).price()) < 0);
    }

    @Test
    @DisplayName("Given trade query, When recent trades requested, Then return executed trades with timestamps")
    void testGetRecentTrades() {
        List<Trade> trades = marketDataService.getRecentTrades("SOL-USDT", 15);
        assertNotNull(trades);
        assertEquals(15, trades.size());
        assertEquals("SOL-USDT", trades.get(0).getSymbol());
        assertNotNull(trades.get(0).getPrice());
        assertNotNull(trades.get(0).getSide());
    }

    @Test
    @DisplayName("Given kline query, When hourly interval requested, Then return OHLCV candles")
    void testGetKlines() {
        List<Kline> klines = marketDataService.getKlines("BTC-USDT", "1h", 24);
        assertNotNull(klines);
        assertEquals(24, klines.size());
        Kline k = klines.get(0);
        assertEquals("BTC-USDT", k.getSymbol());
        assertTrue(k.getHigh().compareTo(k.getLow()) >= 0);
        assertNotNull(k.getVolume());
    }

    @Test
    @DisplayName("Given 24hr stats query, When requested, Then return complete 24hr summary metrics")
    void testGet24hrStats() {
        MarketStats stats = marketDataService.get24hrStats("BNB-USDT");
        assertNotNull(stats);
        assertEquals("BNB-USDT", stats.getSymbol());
        assertNotNull(stats.getSpread());
        assertNotNull(stats.getVolume());
        assertNotNull(stats.getPriceChangePercent());
    }

    @Test
    @DisplayName("Given live ticker update, When updateTicker is called, Then cache is updated with new price")
    void testUpdateTicker() {
        Ticker updated = Ticker.builder()
            .symbol("BTC-USDT")
            .price(new BigDecimal("70100.00"))
            .bid(new BigDecimal("70090.00"))
            .ask(new BigDecimal("70110.00"))
            .timestamp(Instant.now())
            .build();

        marketDataService.updateTicker(updated);

        Ticker retrieved = marketDataService.getTicker("BTC-USDT");
        assertEquals(0, retrieved.getPrice().compareTo(new BigDecimal("70100.00")));
    }
}
