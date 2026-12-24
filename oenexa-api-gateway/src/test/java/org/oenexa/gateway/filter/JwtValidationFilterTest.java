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
        properties.setAsymmetricEnabled(true);
        properties.setAccessTokenExpiration(900000);
        jwtTokenProvider = new JwtTokenProvider(properties);

        UserPrincipal principal = UserPrincipal.builder()
                .id(42L)
                .uuid("user-42")
                .email("user42@oenexa.io")
                .kycTier("TIER2")
                .authorities(java.util.List.of(
                        new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_USER"),
                        new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_TRADER")
                ))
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
    @DisplayName("Given public endpoint request, When filter processes request, Then bypass authentication, strip spoofed identity headers, and continue chain")
    void testFilter_BypassesAuth() {
        // Given
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/auth/login")
                .header("X-User-Id", "spoofed-admin")
                .header("X-Oenexa-Sub", "spoofed-sub")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        // When
        filter.filter(exchange, chain).block();

        // Then
        assertEquals(1, chain.filterCallCount);
        assertNull(chain.recordedExchange.getRequest().getHeaders().getFirst("X-User-Id"));
        assertNull(chain.recordedExchange.getRequest().getHeaders().getFirst("X-Oenexa-Sub"));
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
    @DisplayName("Given OIDC well-known endpoint, When filter processes request, Then bypass auth and strip spoofed headers")
    void testFilter_BypassesWellKnown() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/.well-known/jwks.json")
                .header("X-User-Roles", "ADMIN")
                .header("X-Oenexa-Kyc-Tier", "TIER3")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, chain).block();

        assertEquals(1, chain.filterCallCount);
        assertNull(chain.recordedExchange.getRequest().getHeaders().getFirst("X-User-Roles"));
        assertNull(chain.recordedExchange.getRequest().getHeaders().getFirst("X-Oenexa-Kyc-Tier"));
    }

    @Test
    @DisplayName("Given refresh token used as Bearer token, When filter processes request, Then respond with 401 Unauthorized")
    void testFilter_RejectsRefreshTokenAsBearer() {
        UserPrincipal principal = UserPrincipal.builder()
                .id(42L)
                .uuid("user-42")
                .email("user42@oenexa.io")
                .build();
        String refreshToken = jwtTokenProvider.generateRefreshToken(principal);

        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/wallets")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + refreshToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, chain).block();

        assertEquals(HttpStatus.UNAUTHORIZED, exchange.getResponse().getStatusCode());
        assertEquals(0, chain.filterCallCount);
    }

    @Test
    @DisplayName("Given request with valid JWT token and spoofed X-User-* headers, When filter processes request, Then overwrite with verified JWT claims")
    void testFilter_ValidToken() {
        // Given: real signed JWT token + spoofed identity headers
        MockServerHttpRequest request = MockServerHttpRequest.get("/api/v1/wallets")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validToken)
                .header("X-User-Id", "attacker-override")
                .header("X-User-Roles", "SUPER_ADMIN")
                .header("X-Oenexa-Sub", "attacker-sub")
                .header("X-Oenexa-Kyc-Tier", "INSTITUTIONAL")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        // When
        filter.filter(exchange, chain).block();

        // Then
        assertEquals(1, chain.filterCallCount);
        assertNotNull(chain.recordedExchange);
        HttpHeaders outHeaders = chain.recordedExchange.getRequest().getHeaders();
        assertEquals("user42@oenexa.io", outHeaders.getFirst("X-User-Id"));
        assertEquals("user-42", outHeaders.getFirst("X-Oenexa-Sub"));
        assertEquals("ROLE_USER,ROLE_TRADER", outHeaders.getFirst("X-User-Roles"));
        assertEquals("TIER2", outHeaders.getFirst("X-Oenexa-Kyc-Tier"));
        assertNotNull(outHeaders.getFirst("X-Oenexa-Token-Id"));
    }

    @Test
    @DisplayName("Given external /actuator/** request, When filter processes request, Then block with 403 Forbidden")
    void testFilter_BlocksActuatorEndpoints() {
        MockServerHttpRequest request = MockServerHttpRequest.get("/actuator/prometheus")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + validToken)
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        filter.filter(exchange, chain).block();

        assertEquals(HttpStatus.FORBIDDEN, exchange.getResponse().getStatusCode());
        assertEquals(0, chain.filterCallCount);
    }

    @Test
    @DisplayName("Given single OENXA ID JWT across AI, OENGO, and Chain routes, When filter processes requests, Then propagate unified identity headers")
    void testFilter_UnifiedSsoAcrossProducts() {
        for (String route : java.util.List.of("/api/v1/ai/projects", "/api/v1/oengo/orders", "/api/v1/chain/rpc")) {
            RecordingGatewayFilterChain productChain = new RecordingGatewayFilterChain();
            MockServerHttpRequest request = MockServerHttpRequest.get(route)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + validToken)
                    .build();
            MockServerWebExchange exchange = MockServerWebExchange.from(request);

            filter.filter(exchange, productChain).block();

            assertEquals(1, productChain.filterCallCount, "Expected chain continuation for " + route);
            assertEquals("user-42", productChain.recordedExchange.getRequest().getHeaders().getFirst("X-Oenexa-Sub"));
            assertEquals("ROLE_USER,ROLE_TRADER", productChain.recordedExchange.getRequest().getHeaders().getFirst("X-User-Roles"));
        }
    }

    @Test
    @DisplayName("Given minimal claims, exact /actuator path, and trust secret enabled, When filtered, Then enforce defaults and sign gateway headers")
    void testMinimalClaimsActuatorAndSignedTrust() {
        // Given: exact /actuator path is blocked
        MockServerWebExchange exactActuator = MockServerWebExchange.from(
                MockServerHttpRequest.get("/actuator")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + validToken)
                        .build());
        filter.filter(exactActuator, chain).block();
        assertEquals(HttpStatus.FORBIDDEN, exactActuator.getResponse().getStatusCode());

        // Given: signed gateway filter + minimal token without uuid/roles/kyc/amr/jti
        JwtValidationFilter signedFilter = new JwtValidationFilter(jwtTokenProvider, "shared-gw-hmac-secret-256");
        JwtValidationFilter nullSecretFilter = new JwtValidationFilter(jwtTokenProvider, null);
        assertNotNull(nullSecretFilter);

        UserPrincipal minimal = UserPrincipal.builder()
                .id(5L)
                .email("min@oenexa.io")
                .build();
        String minToken = jwtTokenProvider.generateAccessToken(minimal);

        MockServerWebExchange signedExchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + minToken)
                        .header("X-Oenexa-Gateway-Signature", "spoofed")
                        .build());

        RecordingGatewayFilterChain signedChain = new RecordingGatewayFilterChain();
        signedFilter.filter(signedExchange, signedChain).block();

        assertEquals(1, signedChain.filterCallCount);
        HttpHeaders headers = signedChain.recordedExchange.getRequest().getHeaders();
        assertEquals("min@oenexa.io", headers.getFirst("X-Oenexa-Sub"));
        assertEquals("TIER0", headers.getFirst("X-Oenexa-Kyc-Tier"));
        assertEquals("", headers.getFirst("X-User-Roles"));
        assertNotNull(headers.getFirst("X-Oenexa-Gateway-Timestamp"));
        assertNotNull(headers.getFirst("X-Oenexa-Gateway-Signature"));
        assertNotEquals("spoofed", headers.getFirst("X-Oenexa-Gateway-Signature"));
    }

    @Test
    @DisplayName("Given valid JWT without subject or jti claims, When filtered with trust secret, Then falls back safely to empty strings")
    void testValidJwtWithoutSubjectOrJti() {
        // Given
        byte[] keyBytes = "923d838b93992b8d0300a6e031e42c23576311a3d90f23b7b590e8c1874989e2"
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String bareToken = io.jsonwebtoken.Jwts.builder()
                .issuedAt(new java.util.Date())
                .expiration(new java.util.Date(System.currentTimeMillis() + 60_000L))
                .signWith(io.jsonwebtoken.security.Keys.hmacShaKeyFor(keyBytes))
                .compact();

        JwtValidationFilter signedFilter = new JwtValidationFilter(jwtTokenProvider, "shared-gw-hmac-secret-256");
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/orders")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bareToken)
                        .build());
        RecordingGatewayFilterChain bareChain = new RecordingGatewayFilterChain();

        // When
        signedFilter.filter(exchange, bareChain).block();

        // Then
        assertEquals(1, bareChain.filterCallCount);
        HttpHeaders headers = bareChain.recordedExchange.getRequest().getHeaders();
        assertEquals("", headers.getFirst("X-User-Id"));
        assertEquals("", headers.getFirst("X-Oenexa-Sub"));
        assertEquals("", headers.getFirst("X-Oenexa-Token-Id"));
        assertNotNull(headers.getFirst("X-Oenexa-Gateway-Signature"));
    }
}
