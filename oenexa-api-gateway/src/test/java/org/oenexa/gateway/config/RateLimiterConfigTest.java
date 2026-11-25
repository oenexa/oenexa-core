package org.oenexa.gateway.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import java.net.InetSocketAddress;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("RateLimiterConfig BDD Test Suite")
class RateLimiterConfigTest {

    private final KeyResolver resolver = new RateLimiterConfig().ipKeyResolver();

    @Test
    @DisplayName("Given X-Forwarded-For header, When ipKeyResolver runs, Then extract first client IP cleanly")
    void testForwardedForResolution() {
        // Given
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/orders")
                        .header("X-Forwarded-For", "203.0.113.45, 10.0.0.1")
                        .build());

        // When & Then
        assertEquals("203.0.113.45", resolver.resolve(exchange).block());

        MockServerWebExchange singleForwarded = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/orders")
                        .header("X-Forwarded-For", "198.51.100.7")
                        .build());
        assertEquals("198.51.100.7", resolver.resolve(singleForwarded).block());

        MockServerWebExchange blankForwarded = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/orders")
                        .header("X-Forwarded-For", " , 10.0.0.1")
                        .build());
        assertEquals("unknown", resolver.resolve(blankForwarded).block());
    }

    @Test
    @DisplayName("Given remoteAddress or missing client IP, When ipKeyResolver runs, Then resolve host IP or safe fallback without NPE")
    void testRemoteAddressAndFallbackResolution() {
        // Given: resolved InetSocketAddress
        MockServerWebExchange withIp = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/wallets")
                        .remoteAddress(new InetSocketAddress("127.0.0.1", 50000))
                        .build());
        // Given: unresolved InetSocketAddress (getAddress() == null, getHostString() non-blank)
        MockServerWebExchange unresolvedHost = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/wallets")
                        .remoteAddress(InetSocketAddress.createUnresolved("internal-client.local", 8080))
                        .build());
        // Given: null remoteAddress & blank X-Forwarded-For
        MockServerWebExchange missingAddr = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/wallets")
                        .header("X-Forwarded-For", "   ")
                        .build());

        // When & Then
        assertEquals("127.0.0.1", resolver.resolve(withIp).block());
        assertEquals("internal-client.local", resolver.resolve(unresolvedHost).block());
        assertEquals("unknown", resolver.resolve(missingAddr).block());
    }
}
