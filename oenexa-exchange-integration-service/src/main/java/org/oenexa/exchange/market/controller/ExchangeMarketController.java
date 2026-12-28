package org.oenexa.exchange.market.controller;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.market.dto.ExchangeOrderBookDto;
import org.oenexa.exchange.market.dto.ExchangeStatusDto;
import org.oenexa.exchange.market.dto.ExchangeTickerDto;
import org.oenexa.exchange.market.dto.ExchangeTradeDto;
import org.oenexa.exchange.market.service.ExchangeMarketService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/exchanges")
public class ExchangeMarketController {

    private final ExchangeMarketService marketService;

    public ExchangeMarketController(ExchangeMarketService marketService) {
        this.marketService = marketService;
    }

    @GetMapping("/status")
    public ResponseEntity<List<ExchangeStatusDto>> getAllStatuses() {
        return ResponseEntity.ok(marketService.getAllExchangeStatuses());
    }

    @GetMapping("/{exchangeId}/status")
    public ResponseEntity<ExchangeStatusDto> getStatus(@PathVariable ExchangeId exchangeId) {
        return ResponseEntity.ok(marketService.getExchangeStatus(exchangeId));
    }

    @GetMapping("/{exchangeId}/ticker/{symbol}")
    public ResponseEntity<ExchangeTickerDto> getTicker(
            @PathVariable ExchangeId exchangeId,
            @PathVariable String symbol) {
        return ResponseEntity.ok(marketService.getTicker(exchangeId, symbol));
    }

    @GetMapping("/{exchangeId}/orderbook/{symbol}")
    public ResponseEntity<ExchangeOrderBookDto> getOrderBook(
            @PathVariable ExchangeId exchangeId,
            @PathVariable String symbol,
            @RequestParam(defaultValue = "20") int depth) {
        return ResponseEntity.ok(marketService.getOrderBook(exchangeId, symbol, depth));
    }

    @GetMapping("/{exchangeId}/price/{symbol}")
    public ResponseEntity<Map<String, Object>> getPrice(
            @PathVariable ExchangeId exchangeId,
            @PathVariable String symbol) {
        BigDecimal price = marketService.getPrice(exchangeId, symbol);
        return ResponseEntity.ok(Map.of(
            "exchangeId", exchangeId.name(),
            "symbol", symbol,
            "price", price
        ));
    }

    @GetMapping("/{exchangeId}/trades/{symbol}")
    public ResponseEntity<List<ExchangeTradeDto>> getTradeHistory(
            @PathVariable ExchangeId exchangeId,
            @PathVariable String symbol,
            @RequestParam(defaultValue = "50") int limit) {
        return ResponseEntity.ok(marketService.getTradeHistory(exchangeId, symbol, limit));
    }
}
