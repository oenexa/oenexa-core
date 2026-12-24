package org.oenexa.gateway.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Map;

/**
 * Dynamic circuit-breaker fallback and per-route rate-limit metadata controller
 * for {@code oenexa-api-gateway}.
 */
@RestController
@RequestMapping("/fallback")
public class GatewayFallbackController {

    private final String regionId;
    private final int retryAfterSeconds;
    private final String pqcTlsGroup;
    private final int authReplenish;
    private final int authBurst;
    private final int tradingReplenish;
    private final int tradingBurst;
    private final int withdrawalReplenish;
    private final int withdrawalBurst;

    public GatewayFallbackController(
            @Value("${oenexa.region.id:${OENEXA_REGION_ID:us-east-1}}") String regionId,
            @Value("${oenexa.gateway.fallback.retry-after-seconds:${GATEWAY_FALLBACK_RETRY_AFTER:5}}") int retryAfterSeconds,
            @Value("${oenexa.security.pqc-tls-group:${PQC_TLS_GROUP:X25519MLKEM768}}") String pqcTlsGroup,
            @Value("${AUTH_RATE_LIMIT_REPLENISH:10}") int authReplenish,
            @Value("${AUTH_RATE_LIMIT_BURST:20}") int authBurst,
            @Value("${TRADING_RATE_LIMIT_REPLENISH:100}") int tradingReplenish,
            @Value("${TRADING_RATE_LIMIT_BURST:200}") int tradingBurst,
            @Value("${WITHDRAWAL_RATE_LIMIT_REPLENISH:5}") int withdrawalReplenish,
            @Value("${WITHDRAWAL_RATE_LIMIT_BURST:10}") int withdrawalBurst
    ) {
        this.regionId = regionId;
        this.retryAfterSeconds = retryAfterSeconds;
        this.pqcTlsGroup = pqcTlsGroup;
        this.authReplenish = authReplenish;
        this.authBurst = authBurst;
        this.tradingReplenish = tradingReplenish;
        this.tradingBurst = tradingBurst;
        this.withdrawalReplenish = withdrawalReplenish;
        this.withdrawalBurst = withdrawalBurst;
    }

    @RequestMapping("/{service}")
    public Mono<ResponseEntity<Map<String, Object>>> circuitBreakerFallback(@PathVariable("service") String service) {
        String normalizedService = (service == null || service.isBlank()) ? "upstream" : service.trim();
        Map<String, Object> body = Map.of(
                "status", HttpStatus.SERVICE_UNAVAILABLE.value(),
                "error", "SERVICE_UNAVAILABLE",
                "service", normalizedService,
                "region", regionId,
                "pqcTlsGroup", pqcTlsGroup,
                "retryAfterSeconds", retryAfterSeconds,
                "message", "Upstream service '" + normalizedService + "' is temporarily unavailable; please retry.",
                "timestamp", Instant.now().toString()
        );
        return Mono.just(ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header("Retry-After", String.valueOf(retryAfterSeconds))
                .body(body));
    }

    @GetMapping("/rate-limits")
    public Mono<ResponseEntity<Map<String, Object>>> activeRateLimits() {
        return Mono.just(ResponseEntity.ok(Map.of(
                "region", regionId,
                "pqcTlsGroup", pqcTlsGroup,
                "routes", Map.of(
                        "identity-service", Map.of("replenishRate", authReplenish, "burstCapacity", authBurst),
                        "trading-service", Map.of("replenishRate", tradingReplenish, "burstCapacity", tradingBurst),
                        "withdrawal-service", Map.of("replenishRate", withdrawalReplenish, "burstCapacity", withdrawalBurst)
                )
        )));
    }
}
