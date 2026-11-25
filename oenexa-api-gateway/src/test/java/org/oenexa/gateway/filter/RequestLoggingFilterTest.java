package org.oenexa.gateway.filter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RequestLoggingFilter BDD Test Suite")
class RequestLoggingFilterTest {

    @Test
    @DisplayName("Given request without X-Correlation-Id, When filtered, Then generates and propagates correlation ID")
    void testGeneratesCorrelationIdAndLogs() {
        // Given
        RequestLoggingFilter filter = new RequestLoggingFilter();
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/market-data/tickers").build());
        exchange.getResponse().setStatusCode(HttpStatus.OK);
        final ServerWebExchange[] captured = new ServerWebExchange[1];
        GatewayFilterChain chain = ex -> {
            captured[0] = ex;
            return Mono.empty();
        };

        // When
        filter.filter(exchange, chain).block();

        // Then
        assertEquals(-2, filter.getOrder());
        String forwardedId = captured[0].getRequest().getHeaders().getFirst(RequestLoggingFilter.CORRELATION_ID_HEADER);
        assertNotNull(forwardedId);
        assertFalse(forwardedId.isBlank());
        assertEquals(forwardedId, exchange.getResponse().getHeaders().getFirst(RequestLoggingFilter.CORRELATION_ID_HEADER));
    }

    @Test
    @DisplayName("Given request with existing X-Correlation-Id and null response status, When filtered, Then preserves header")
    void testPreservesExistingCorrelationId() {
        // Given
        RequestLoggingFilter filter = new RequestLoggingFilter();
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/api/v1/orders")
                        .header(RequestLoggingFilter.CORRELATION_ID_HEADER, "  corr-ext-991  ")
                        .build());
        MockServerWebExchange blankExchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/wallets")
                        .header(RequestLoggingFilter.CORRELATION_ID_HEADER, "   ")
                        .build());

        // When
        filter.filter(exchange, ex -> Mono.empty()).block();
        filter.filter(blankExchange, ex -> Mono.empty()).block();

        // Then
        assertEquals("corr-ext-991", exchange.getResponse().getHeaders().getFirst(RequestLoggingFilter.CORRELATION_ID_HEADER));
        assertNotNull(blankExchange.getResponse().getHeaders().getFirst(RequestLoggingFilter.CORRELATION_ID_HEADER));
    }
}
