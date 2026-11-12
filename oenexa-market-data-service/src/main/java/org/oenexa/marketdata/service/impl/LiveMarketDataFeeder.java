package org.oenexa.marketdata.service.impl;

import org.oenexa.marketdata.model.OrderBookSnapshot;
import org.oenexa.marketdata.model.Ticker;
import org.oenexa.marketdata.service.MarketDataService;
import org.oenexa.marketdata.service.PriceFeedService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class LiveMarketDataFeeder {

    private static final Logger log = LoggerFactory.getLogger(LiveMarketDataFeeder.class);

    private final MarketDataService marketDataService;
    private final PriceFeedService priceFeedService;

    private static final List<String> CORE_SYMBOLS = List.of(
        "BTC-USDT", "ETH-USDT", "SOL-USDT", "BNB-USDT", "ONXC-USDT"
    );

    @Autowired
    public LiveMarketDataFeeder(MarketDataService marketDataService, PriceFeedService priceFeedService) {
        this.marketDataService = marketDataService;
        this.priceFeedService = priceFeedService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        syncLiveMarketData();
    }

    @Scheduled(fixedRate = 3000, initialDelay = 3000)
    public void scheduledSync() {
        syncLiveMarketData();
    }

    private void syncLiveMarketData() {
        try {
            List<Ticker> liveTickers = priceFeedService.fetchAllLiveTickers();
            for (Ticker t : liveTickers) {
                marketDataService.updateTicker(t);
            }

            for (String sym : CORE_SYMBOLS) {
                priceFeedService.fetchLiveOrderBook(sym, 20).ifPresent(marketDataService::updateOrderBook);
            }
        } catch (Exception e) {
            log.debug("Live market data sync cycle skipped: {}", e.getMessage());
        }
    }
}
