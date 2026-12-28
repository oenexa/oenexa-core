package org.oenexa.exchange.trading.controller;

import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.trading.dto.ExchangeBalanceDto;
import org.oenexa.exchange.trading.dto.ExchangeOrderRequestDto;
import org.oenexa.exchange.trading.dto.ExchangeOrderResponseDto;
import org.oenexa.exchange.trading.service.ExchangeTradeService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/exchanges")
public class ExchangeTradeController {

    private final ExchangeTradeService tradeService;

    public ExchangeTradeController(ExchangeTradeService tradeService) {
        this.tradeService = tradeService;
    }

    @PostMapping("/{exchangeId}/orders")
    public ResponseEntity<ExchangeOrderResponseDto> placeOrder(
            @PathVariable ExchangeId exchangeId,
            @RequestBody ExchangeOrderRequestDto request) {
        ExchangeOrderResponseDto response = tradeService.placeOrder(exchangeId, request);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{exchangeId}/orders/{exchangeOrderId}")
    public ResponseEntity<ExchangeOrderResponseDto> cancelOrder(
            @PathVariable ExchangeId exchangeId,
            @PathVariable String exchangeOrderId,
            @RequestParam(defaultValue = "BTC-USDT") String symbol) {
        ExchangeOrderResponseDto response = tradeService.cancelOrder(exchangeId, exchangeOrderId, symbol);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{exchangeId}/balances")
    public ResponseEntity<List<ExchangeBalanceDto>> getBalances(
            @PathVariable ExchangeId exchangeId) {
        return ResponseEntity.ok(tradeService.getBalances(exchangeId));
    }
}
