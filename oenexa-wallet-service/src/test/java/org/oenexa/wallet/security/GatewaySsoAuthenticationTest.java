package org.oenexa.wallet.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Wallet Service Gateway SSO Authentication Tests")
class GatewaySsoAuthenticationTest {

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Authenticates request using gateway-verified X-Oenexa-Sub and X-User-Roles without local user lookup")
    void authenticatesFromGatewayHeaders() throws Exception {
        AtomicBoolean userLookupCalled = new AtomicBoolean(false);
        JwtUtil jwtUtil = new JwtUtil();
        UserDetailsService userDetailsService = username -> {
            userLookupCalled.set(true);
            throw new UsernameNotFoundException("No local user");
        };
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtUtil, userDetailsService);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/wallets");
        request.addHeader("X-Oenexa-Sub", "sub-uuid-999");
        request.addHeader("X-User-Roles", "ROLE_USER,ROLE_TRADER");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals("sub-uuid-999", auth.getName());
        assertTrue(auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_TRADER")));
        assertFalse(userLookupCalled.get());
        assertNotNull(chain.getRequest());
    }

    @Test
    @DisplayName("Falls back to gateway SSO headers when Bearer token is an upstream OENXA ID RS256 token")
    void fallsBackToGatewayHeadersWhenLegacyJwtParsingFails() throws Exception {
        JwtUtil jwtUtil = new JwtUtil() {
            @Override
            public String extractUsername(String token) {
                throw new IllegalArgumentException("RS256 token");
            }
        };
        UserDetailsService userDetailsService = username -> {
            throw new UsernameNotFoundException("No local user");
        };
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtUtil, userDetailsService);

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/wallets");
        request.addHeader("Authorization", "Bearer rs256.gateway.token");
        request.addHeader("X-Oenexa-Sub", "sub-uuid-123");
        request.addHeader("X-User-Roles", "ROLE_USER");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals("sub-uuid-123", auth.getName());
        assertNotNull(chain.getRequest());
    }
}
