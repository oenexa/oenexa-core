package org.oenexa.gateway.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("GatewayFallbackController: Dynamic Circuit-Breaker Fallback & Per-Route Rate Limits")
class GatewayFallbackControllerTest {

    @Test
    @DisplayName("Given an unavailable upstream service, when fallback is invoked, then 503 with Retry-After and PQC TLS metadata is returned")
    void givenUnavailableService_whenFallbackInvoked_thenReturns503WithDynamicMetadata() {
        GatewayFallbackController controller = new GatewayFallbackController(
                "eu-central-1", 7, "X25519MLKEM768", 10, 20, 100, 200, 5, 10);

        var resp = controller.circuitBreakerFallback(" trading-service ").block();
        assertNotNull(resp);
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, resp.getStatusCode());
        assertEquals("7", resp.getHeaders().getFirst("Retry-After"));
        assertNotNull(resp.getBody());
        assertEquals("trading-service", resp.getBody().get("service"));
        assertEquals("eu-central-1", resp.getBody().get("region"));
        assertEquals("X25519MLKEM768", resp.getBody().get("pqcTlsGroup"));
    }

    @Test
    @DisplayName("Given null or blank service name, when fallback is invoked, then service normalizes to upstream")
    void givenBlankOrNullService_whenFallbackInvoked_thenNormalizesToUpstream() {
        GatewayFallbackController controller = new GatewayFallbackController(
                "us-east-1", 5, "X25519MLKEM768", 10, 20, 100, 200, 5, 10);

        var nullResp = controller.circuitBreakerFallback(null).block();
        var blankResp = controller.circuitBreakerFallback("   ").block();

        assertEquals("upstream", nullResp.getBody().get("service"));
        assertEquals("upstream", blankResp.getBody().get("service"));
    }

    @Test
    @DisplayName("Given dynamic env-driven route limits, when querying activeRateLimits, then exact per-route policies are returned")
    void givenDynamicRateLimits_whenQueryingActiveRateLimits_thenReturnsConfiguredRoutes() {
        GatewayFallbackController controller = new GatewayFallbackController(
                "ap-southeast-1", 5, "X25519MLKEM768", 12, 24, 150, 300, 3, 6);

        var resp = controller.activeRateLimits().block();
        assertNotNull(resp);
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        assertEquals("X25519MLKEM768", resp.getBody().get("pqcTlsGroup"));
        @SuppressWarnings("unchecked")
        Map<String, Object> routes = (Map<String, Object>) resp.getBody().get("routes");
        assertTrue(routes.containsKey("identity-service"));
        assertTrue(routes.containsKey("trading-service"));
        assertTrue(routes.containsKey("withdrawal-service"));
    }
}
