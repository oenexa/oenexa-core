package org.oenexa.gateway.filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.security.jwt.JwtProperties;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.oenexa.security.model.UserPrincipal;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("JwtValidationFilter BDD Test Suite")
class JwtValidationFilterTest {

    static class RecordingGatewayFilterChain implements GatewayFilterChain {
        int filterCallCount = 0;
        ServerWebExchange recordedExchange;

        @Override
        public Mono<Void> filter(ServerWebExchange exchange) {
            this.filterCallCount++;
            this.recordedExchange = exchange;
            return Mono.empty();
        }
    }

    private JwtTokenProvider jwtTokenProvider;
    private JwtValidationFilter filter;
    private RecordingGatewayFilterChain chain;
    private String validToken;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("923d838b93992b8d0300a6e031e42c23576311a3d90f23b7b590e8c1874989e2");
        properties.setAccessTokenExpiration(900000);
        jwtTokenProvider = new JwtTokenProvider(properties);

        UserPrincipal principal = UserPrincipal.builder()
                .id(42L)
                .uuid("user-42")
                .email("user42@oenexa.io")
                .build();
        validToken = jwtTokenProvider.generateAccessToken(principal);

        filter = new JwtValidationFilter(jwtTokenProvider);
        chain = new RecordingGatewayFilterChain();
    }

    @Test
    @DisplayName("Given filter instance, When getOrder is queried, Then return precedence -1")
    void testGetOrder() {
        assertEquals(-1, filter.getOrder());
    }

    @Test
    @DisplayName("Given public endpoint request, When filter processes request, Then bypass authentication and continue chain")
    void testFilter_BypassesAuth() {
        // Given
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/auth/login").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        // When
        filter.filter(exchange, chain).block();

        // Then
        assertEquals(1, chain.filterCallCount);
        assertSame(exchange, chain.recordedExchange);
    }

    @Test
    @DisplayName("Given request without Authorization header, When filter processes request, Then respond with 401 Unauthorized")
    void testFilter_NoAuthHeader() {
        // Given
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/wallets").build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        // When
        filter.filter(exchange, chain).block();

        // Then
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        assertEquals(0, chain.filterCallCount);
    }

    @Test
    @DisplayName("Given request with non-Bearer Authorization header, When filter processes request, Then respond with 401 Unauthorized")
    void testFilter_InvalidAuthHeaderPrefix() {
        // Given
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/wallets")
                .header(HttpHeaders.AUTHORIZATION, "Basic dGVzdDp0ZXN0")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        // When
        filter.filter(exchange, chain).block();

        // Then
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        assertEquals(0, chain.filterCallCount);
    }

    @Test
    @DisplayName("Given request with invalid JWT token, When filter processes request, Then respond with 401 Unauthorized")
    void testFilter_InvalidToken() {
        // Given
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/wallets")
                .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-tampered-token")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        // When
        filter.filter(exchange, chain).block();

        // Then
        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        assertEquals(0, chain.filterCallCount);
    }

    @Test
    @DisplayName("Given request with valid JWT token, When filter processes request, Then forward request with X-User-Id header")
    void testFilter_ValidToken() {
        // Given: real signed JWT token
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/wallets")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        // When
        filter.filter(exchange, chain).block();

        // Then
        assertEquals(1, chain.filterCallCount);
        assertNotNull(chain.recordedExchange);
        assertEquals("user42@oenexa.io", chain.recordedExchange.getRequest().getHeaders().getFirst("X-User-Id"));
    }
}
