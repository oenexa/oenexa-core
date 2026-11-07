package org.oenexa.marketdata.controller;

import org.oenexa.marketdata.model.Kline;
import org.oenexa.marketdata.model.MarketStats;
import org.oenexa.marketdata.model.OrderBookSnapshot;
import org.oenexa.marketdata.model.Ticker;
import org.oenexa.marketdata.model.Trade;
import org.oenexa.marketdata.service.MarketDataService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/market")
public class MarketDataController {

    private final MarketDataService marketDataService;

    public MarketDataController(MarketDataService marketDataService) {
        this.marketDataService = marketDataService;
    }

    @GetMapping("/ticker")
    public ResponseEntity<?> getTicker(@RequestParam(required = false) String symbol) {
        if (symbol != null && !symbol.isBlank()) {
            return ResponseEntity.ok(marketDataService.getTicker(symbol));
        }
        return ResponseEntity.ok(marketDataService.getAllTickers());
    }

    @GetMapping("/orderbook")
    public ResponseEntity<OrderBookSnapshot> getOrderbook(
            @RequestParam(defaultValue = "BTC-USDT") String symbol,
            @RequestParam(defaultValue = "20") int depth) {
        return ResponseEntity.ok(marketDataService.getOrderBook(symbol, depth));
    }

    @GetMapping("/trades")
    public ResponseEntity<List<Trade>> getTrades(
            @RequestParam(defaultValue = "BTC-USDT") String symbol,
            @RequestParam(defaultValue = "50") int limit) {
        return ResponseEntity.ok(marketDataService.getRecentTrades(symbol, limit));
    }

    @GetMapping("/klines")
    public ResponseEntity<List<Kline>> getKlines(
            @RequestParam(defaultValue = "BTC-USDT") String symbol,
            @RequestParam(defaultValue = "1h") String interval,
            @RequestParam(defaultValue = "100") int limit) {
        return ResponseEntity.ok(marketDataService.getKlines(symbol, interval, limit));
    }

    @GetMapping("/24hr")
    public ResponseEntity<?> get24hrStats(@RequestParam(required = false) String symbol) {
        if (symbol != null && !symbol.isBlank()) {
            return ResponseEntity.ok(marketDataService.get24hrStats(symbol));
        }
        return ResponseEntity.ok(marketDataService.getAll24hrStats());
    }
}
