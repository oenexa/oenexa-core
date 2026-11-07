package org.oenexa.exchange.controller;

import jakarta.validation.Valid;
import org.oenexa.exchange.dto.ExchangeCredentialsResponse;
import org.oenexa.exchange.dto.RegisterExchangeCredentialsRequest;
import org.oenexa.exchange.entity.ExchangeId;
import org.oenexa.exchange.service.ExchangeIntegrationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/exchanges/credentials")
public class ExchangeCredentialsController {

    private final ExchangeIntegrationService exchangeService;

    public ExchangeCredentialsController(ExchangeIntegrationService exchangeService) {
        this.exchangeService = exchangeService;
    }

    @PostMapping
    public ResponseEntity<ExchangeCredentialsResponse> registerCredentials(
            @Valid @RequestBody RegisterExchangeCredentialsRequest request) {
        ExchangeCredentialsResponse response = exchangeService.registerCredentials(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{credentialsId}/validate")
    public ResponseEntity<ExchangeCredentialsResponse> validateAndActivate(
            @PathVariable String credentialsId) {
        ExchangeCredentialsResponse response = exchangeService.validateAndActivate(credentialsId);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<List<ExchangeCredentialsResponse>> getCredentials(
            @RequestParam(required = false) ExchangeId exchangeId) {
        return ResponseEntity.ok(exchangeService.getCredentials(exchangeId));
    }
}
