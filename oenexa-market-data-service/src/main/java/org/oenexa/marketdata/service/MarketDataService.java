package org.oenexa.marketdata.service;

import org.oenexa.marketdata.model.*;

import java.util.List;

public interface MarketDataService {
    Ticker getTicker(String symbol);
    List<Ticker> getAllTickers();
    OrderBookSnapshot getOrderBook(String symbol, int depth);
    List<Trade> getRecentTrades(String symbol, int limit);
    List<Kline> getKlines(String symbol, String interval, int limit);
    MarketStats get24hrStats(String symbol);
    List<MarketStats> getAll24hrStats();
    void updateTicker(Ticker ticker);
    void updateOrderBook(OrderBookSnapshot orderBook);
}
