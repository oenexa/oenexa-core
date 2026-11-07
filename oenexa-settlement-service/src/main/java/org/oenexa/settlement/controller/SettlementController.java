package org.oenexa.settlement.controller;

import jakarta.validation.Valid;
import org.oenexa.settlement.dto.ExchangeObligationDto;
import org.oenexa.settlement.dto.SettleTradeRequest;
import org.oenexa.settlement.dto.SettlementResponseDto;
import org.oenexa.settlement.service.SettlementService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/settlement")
public class SettlementController {

    private final SettlementService settlementService;

    public SettlementController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    @PostMapping("/trades")
    public ResponseEntity<SettlementResponseDto> settleTrade(@Valid @RequestBody SettleTradeRequest request) {
        return ResponseEntity.ok(settlementService.settleTrade(request));
    }

    @GetMapping("/trades/{tradeId}")
    public ResponseEntity<SettlementResponseDto> getSettlementByTradeId(@PathVariable String tradeId) {
        return ResponseEntity.ok(settlementService.getSettlementByTradeId(tradeId));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<SettlementResponseDto>> getSettlementsByUser(@PathVariable String userId) {
        return ResponseEntity.ok(settlementService.getSettlementsByUser(userId));
    }

    @GetMapping("/obligations")
    public ResponseEntity<List<ExchangeObligationDto>> getExchangeObligations() {
        return ResponseEntity.ok(settlementService.getExchangeObligations());
    }

    @PostMapping("/obligations/reconcile")
    public ResponseEntity<ExchangeObligationDto> reconcileObligation(
            @RequestParam String exchangeId,
            @RequestParam String currency,
            @RequestParam BigDecimal clearAmount) {
        return ResponseEntity.ok(settlementService.reconcileExchangeObligation(exchangeId, currency, clearAmount));
    }
}
