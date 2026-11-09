package org.oenexa.marketdata.service;

import org.oenexa.marketdata.model.OrderBookSnapshot;
import org.oenexa.marketdata.model.Ticker;
import org.oenexa.marketdata.model.Trade;

import java.util.List;
import java.util.Optional;

public interface PriceFeedService {
    Optional<Ticker> fetchLiveTicker(String symbol);
    List<Ticker> fetchAllLiveTickers();
    Optional<OrderBookSnapshot> fetchLiveOrderBook(String symbol, int depth);
    List<Trade> fetchLiveTrades(String symbol, int limit);
}
