package org.oenexa.marketdata.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.marketdata.model.OrderBookSnapshot;
import org.oenexa.marketdata.model.Ticker;
import org.oenexa.marketdata.model.Trade;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class InstitutionalPriceFeedServiceImplTest {

    private InstitutionalPriceFeedServiceImpl priceFeedService;

    @BeforeEach
    void setUp() {
        priceFeedService = new InstitutionalPriceFeedServiceImpl(null, null);
    }

    @Test
    @DisplayName("Given external symbol BTC-USDT, When fetching live ticker, Then return valid ticker with positive price and spread")
    void testFetchLiveTicker() {
        Optional<Ticker> tickerOpt = priceFeedService.fetchLiveTicker("BTC-USDT");
        assertTrue(tickerOpt.isPresent());
        Ticker t = tickerOpt.get();
        assertEquals("BTC-USDT", t.getSymbol());
        assertNotNull(t.getPrice());
        assertTrue(t.getPrice().compareTo(BigDecimal.ZERO) > 0);
        assertTrue(t.getAsk().compareTo(t.getBid()) > 0);
    }

    @Test
    @DisplayName("Given native Layer-1 coin ONXC-USDT, When fetching live ticker, Then return native ticker with network metrics")
    void testFetchNativeOnxcTicker() {
        Optional<Ticker> onxcOpt = priceFeedService.fetchLiveTicker("ONXC-USDT");
        assertTrue(onxcOpt.isPresent());
        Ticker onxc = onxcOpt.get();
        assertEquals("ONXC-USDT", onxc.getSymbol());
        assertEquals(0, onxc.getPrice().compareTo(new BigDecimal("12.50")));
        assertNotNull(onxc.getVolume24h());
        assertTrue(onxc.getVolume24h().compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    @DisplayName("Given batch ticker request, When fetchAllLiveTickers called, Then return all major cryptocurrency tickers")
    void testFetchAllLiveTickers() {
        List<Ticker> tickers = priceFeedService.fetchAllLiveTickers();
        assertNotNull(tickers);
        assertTrue(tickers.size() >= 14);
        assertTrue(tickers.stream().anyMatch(t -> "BTC-USDT".equals(t.getSymbol())));
        assertTrue(tickers.stream().anyMatch(t -> "ONXC-USDT".equals(t.getSymbol())));
    }

    @Test
    @DisplayName("Given depth query, When fetchLiveOrderBook called, Then return order book with bids and asks")
    void testFetchLiveOrderBook() {
        Optional<OrderBookSnapshot> obOpt = priceFeedService.fetchLiveOrderBook("ETH-USDT", 20);
        assertTrue(obOpt.isPresent());
        OrderBookSnapshot ob = obOpt.get();
        assertEquals("ETH-USDT", ob.getSymbol());
        assertFalse(ob.getBids().isEmpty());
        assertFalse(ob.getAsks().isEmpty());
    }

    @Test
    @DisplayName("Given trade query, When fetchLiveTrades called, Then return recent trades with price and side")
    void testFetchLiveTrades() {
        List<Trade> trades = priceFeedService.fetchLiveTrades("SOL-USDT", 10);
        assertNotNull(trades);
        assertFalse(trades.isEmpty());
        assertNotNull(trades.get(0).getPrice());
        assertNotNull(trades.get(0).getSide());
    }
}
