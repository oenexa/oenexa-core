package org.oenexa.exchange.controller;

import org.oenexa.exchange.dto.ExchangeOrderBookDto;
import org.oenexa.exchange.dto.ExchangeStatusDto;
import org.oenexa.exchange.dto.ExchangeTickerDto;
import org.oenexa.exchange.dto.ExchangeTradeDto;
import org.oenexa.exchange.entity.ExchangeId;
import org.oenexa.exchange.service.ExchangeIntegrationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/exchanges")
public class ExchangeMarketController {

    private final ExchangeIntegrationService exchangeService;

    public ExchangeMarketController(ExchangeIntegrationService exchangeService) {
        this.exchangeService = exchangeService;
    }

    @GetMapping("/status")
    public ResponseEntity<List<ExchangeStatusDto>> getAllStatuses() {
        return ResponseEntity.ok(exchangeService.getAllExchangeStatuses());
    }

    @GetMapping("/{exchangeId}/status")
    public ResponseEntity<ExchangeStatusDto> getStatus(@PathVariable ExchangeId exchangeId) {
        return ResponseEntity.ok(exchangeService.getExchangeStatus(exchangeId));
    }

    @GetMapping("/{exchangeId}/ticker/{symbol}")
    public ResponseEntity<ExchangeTickerDto> getTicker(
            @PathVariable ExchangeId exchangeId,
            @PathVariable String symbol) {
        return ResponseEntity.ok(exchangeService.getTicker(exchangeId, symbol));
    }

    @GetMapping("/{exchangeId}/orderbook/{symbol}")
    public ResponseEntity<ExchangeOrderBookDto> getOrderBook(
            @PathVariable ExchangeId exchangeId,
            @PathVariable String symbol,
            @RequestParam(defaultValue = "20") int depth) {
        return ResponseEntity.ok(exchangeService.getOrderBook(exchangeId, symbol, depth));
    }

    @GetMapping("/{exchangeId}/price/{symbol}")
    public ResponseEntity<Map<String, Object>> getPrice(
            @PathVariable ExchangeId exchangeId,
            @PathVariable String symbol) {
        BigDecimal price = exchangeService.getPrice(exchangeId, symbol);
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
        return ResponseEntity.ok(exchangeService.getTradeHistory(exchangeId, symbol, limit));
    }
}
