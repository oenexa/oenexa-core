package org.oenexa.exchange.credentials.controller;

import jakarta.validation.Valid;
import org.oenexa.exchange.common.model.ExchangeId;
import org.oenexa.exchange.credentials.dto.ExchangeCredentialsResponse;
import org.oenexa.exchange.credentials.dto.RegisterExchangeCredentialsRequest;
import org.oenexa.exchange.credentials.service.ExchangeCredentialsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/exchanges/credentials")
public class ExchangeCredentialsController {

    private final ExchangeCredentialsService credentialsService;

    public ExchangeCredentialsController(ExchangeCredentialsService credentialsService) {
        this.credentialsService = credentialsService;
    }

    @PostMapping
    public ResponseEntity<ExchangeCredentialsResponse> registerCredentials(
            @Valid @RequestBody RegisterExchangeCredentialsRequest request) {
        ExchangeCredentialsResponse response = credentialsService.registerCredentials(request);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{credentialsId}/validate")
    public ResponseEntity<ExchangeCredentialsResponse> validateAndActivate(
            @PathVariable String credentialsId) {
        ExchangeCredentialsResponse response = credentialsService.validateAndActivate(credentialsId);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<List<ExchangeCredentialsResponse>> getCredentials(
            @RequestParam(required = false) ExchangeId exchangeId) {
        return ResponseEntity.ok(credentialsService.getCredentials(exchangeId));
    }
}
