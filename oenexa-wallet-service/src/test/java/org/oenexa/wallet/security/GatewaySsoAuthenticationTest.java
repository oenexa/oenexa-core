package org.oenexa.wallet.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.AccountStatus;
import org.oenexa.security.gateway.GatewayTrustVerifier;
import org.oenexa.security.jwt.JwtProperties;
import org.oenexa.security.jwt.JwtTokenProvider;
import org.oenexa.security.model.UserPrincipal;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Wallet Service Cryptographic Gateway SSO & JWT Security Tests")
class GatewaySsoAuthenticationTest {

    private static final String JWT_SECRET = "404E635266556A586E3272357538782F413F4428472B4B6250645367566B5970";
    private static final String GATEWAY_SECRET = "test-gateway-trust-secret-for-wallet-tests";

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Given unsigned forwarded identity headers, When filter executes, Then reject header spoofing and leave SecurityContext empty")
    void rejectsUnsignedGatewayHeaders() throws Exception {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(configuredJwtUtil(), failingLookup(new AtomicBoolean()), null, GATEWAY_SECRET);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/wallets");
        request.addHeader("X-Oenexa-Sub", "spoofed-admin");
        request.addHeader("X-User-Roles", "ROLE_ADMIN");

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    @DisplayName("Given HMAC-signed gateway headers, When filter executes, Then authenticate without local user lookup")
    void authenticatesFromSignedGatewayHeaders() throws Exception {
        AtomicBoolean userLookupCalled = new AtomicBoolean(false);
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(configuredJwtUtil(), failingLookup(userLookupCalled), null, GATEWAY_SECRET);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/wallets");
        long ts = System.currentTimeMillis();
        String sig = GatewayTrustVerifier.signIdentityHeaders("sub-uuid-999", null, "ROLE_USER,ROLE_TRADER", ts, GATEWAY_SECRET);
        request.addHeader("X-Oenexa-Sub", "sub-uuid-999");
        request.addHeader("X-User-Roles", "ROLE_USER,ROLE_TRADER");
        request.addHeader(GatewayTrustVerifier.HEADER_GATEWAY_TIMESTAMP, String.valueOf(ts));
        request.addHeader(GatewayTrustVerifier.HEADER_GATEWAY_SIGNATURE, sig);

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals("sub-uuid-999", auth.getName());
        assertTrue(auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_TRADER")));
        assertFalse(userLookupCalled.get());
    }

    @Test
    @DisplayName("Given foreign RS256 Bearer token plus signed gateway headers, When filter falls back, Then authenticate from gateway signature")
    void fallsBackToSignedGatewayHeaders() throws Exception {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(configuredJwtUtil(), failingLookup(new AtomicBoolean()), null, GATEWAY_SECRET);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/wallets");
        long ts = System.currentTimeMillis();
        String sig = GatewayTrustVerifier.signIdentityHeaders("sub-uuid-123", null, "ROLE_USER", ts, GATEWAY_SECRET);
        request.addHeader("Authorization", "Bearer rs256.gateway.token");
        request.addHeader("X-Oenexa-Sub", "sub-uuid-123");
        request.addHeader("X-User-Roles", "ROLE_USER");
        request.addHeader(GatewayTrustVerifier.HEADER_GATEWAY_TIMESTAMP, String.valueOf(ts));
        request.addHeader(GatewayTrustVerifier.HEADER_GATEWAY_SIGNATURE, sig);

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals("sub-uuid-123", auth.getName());
    }

    @Test
    @DisplayName("Given platform access and refresh JWTs, When filter inspects tokens, Then accept access and reject refresh tokens")
    void authenticatesPlatformJwtAndRejectsRefresh() throws Exception {
        JwtProperties props = new JwtProperties();
        props.setSecret(JWT_SECRET);
        props.setIssuer("oenexa");
        JwtTokenProvider provider = new JwtTokenProvider(props);
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(configuredJwtUtil(), failingLookup(new AtomicBoolean()), provider, GATEWAY_SECRET);

        UserPrincipal principal = UserPrincipal.builder()
                .id(1L).uuid("u-1").email("trader@oenexa.org")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .status(AccountStatus.ACTIVE).enabled(true).build();

        String accessJwt = provider.generateAccessToken(principal);
        String refreshJwt = provider.generateRefreshToken(principal);

        MockHttpServletRequest reqAccess = new MockHttpServletRequest("GET", "/api/v1/wallets");
        reqAccess.addHeader("Authorization", "Bearer " + accessJwt);
        filter.doFilter(reqAccess, new MockHttpServletResponse(), new MockFilterChain());
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());

        SecurityContextHolder.clearContext();
        MockHttpServletRequest reqRefresh = new MockHttpServletRequest("GET", "/api/v1/wallets");
        reqRefresh.addHeader("Authorization", "Bearer " + refreshJwt);
        filter.doFilter(reqRefresh, new MockHttpServletResponse(), new MockFilterChain());
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        // Blank secret in JwtUtil must fail closed
        JwtUtil unconfigured = new JwtUtil();
        assertThrows(IllegalStateException.class, () -> unconfigured.generateToken(new User("a", "b", List.of())));
    }

    private static JwtUtil configuredJwtUtil() {
        JwtUtil util = new JwtUtil();
        ReflectionTestUtils.setField(util, "secret", JWT_SECRET);
        ReflectionTestUtils.setField(util, "jwtExpirationMs", 86400000);
        return util;
    }

    private static UserDetailsService failingLookup(AtomicBoolean called) {
        return username -> {
            called.set(true);
            throw new UsernameNotFoundException("No local user");
        };
    }
}
