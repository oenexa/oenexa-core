package org.oenexa.exchange.controller;

import org.oenexa.exchange.dto.ExchangeBalanceDto;
import org.oenexa.exchange.dto.ExchangeOrderRequestDto;
import org.oenexa.exchange.dto.ExchangeOrderResponseDto;
import org.oenexa.exchange.entity.ExchangeId;
import org.oenexa.exchange.service.ExchangeIntegrationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/exchanges")
public class ExchangeTradeController {

    private final ExchangeIntegrationService exchangeService;

    public ExchangeTradeController(ExchangeIntegrationService exchangeService) {
        this.exchangeService = exchangeService;
    }

    @PostMapping("/{exchangeId}/orders")
    public ResponseEntity<ExchangeOrderResponseDto> placeOrder(
            @PathVariable ExchangeId exchangeId,
            @RequestBody ExchangeOrderRequestDto request) {
        ExchangeOrderResponseDto response = exchangeService.placeOrder(exchangeId, request);
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/{exchangeId}/orders/{exchangeOrderId}")
    public ResponseEntity<ExchangeOrderResponseDto> cancelOrder(
            @PathVariable ExchangeId exchangeId,
            @PathVariable String exchangeOrderId,
            @RequestParam(defaultValue = "BTC-USDT") String symbol) {
        ExchangeOrderResponseDto response = exchangeService.cancelOrder(exchangeId, exchangeOrderId, symbol);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{exchangeId}/balances")
    public ResponseEntity<List<ExchangeBalanceDto>> getBalances(
            @PathVariable ExchangeId exchangeId) {
        return ResponseEntity.ok(exchangeService.getBalances(exchangeId));
    }
}
