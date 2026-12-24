package org.oenexa.security.jwt;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.security.gateway.GatewayTrustVerifier;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Security Common Edge-Branch Coverage BDD Test Suite")
class SecurityCommonCoverageTest {

    private static final String TEST_SECRET = "923d838b93992b8d0300a6e031e42c23576311a3d90f23b7b590e8c1874989e2";

    @Test
    @DisplayName("Given JWT with non-list roles claim, When extracting roles, Then returns empty list")
    void givenNonListRolesClaim_whenExtractingRoles_thenReturnsEmptyList() {
        // Given
        JwtProperties props = new JwtProperties();
        props.setSecret(TEST_SECRET);
        JwtTokenProvider provider = new JwtTokenProvider(props);
        String token = Jwts.builder()
                .subject("user@oenexa.io")
                .claim("roles", "ROLE_USER")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000L))
                .signWith(Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        // When / Then
        assertTrue(provider.getRolesFromToken(token).isEmpty());
    }

    @Test
    @DisplayName("Given signed gateway headers with blank roles and null subjectUuid, When verified and filtered, Then authenticates safely")
    void givenSignedHeadersWithBlankRoles_whenFiltered_thenAuthenticates() throws Exception {
        // Given
        SecurityContextHolder.clearContext();
        long now = System.currentTimeMillis();
        String sigNullSub = GatewayTrustVerifier.signIdentityHeaders(null, "u@oenexa.io", "", now, TEST_SECRET);
        assertTrue(GatewayTrustVerifier.verifyIdentityHeaders(null, "u@oenexa.io", "", String.valueOf(now), sigNullSub, TEST_SECRET, now));

        String sigSub = GatewayTrustVerifier.signIdentityHeaders("sub-1", "u@oenexa.io", "   ", now, TEST_SECRET);
        JwtProperties props = new JwtProperties();
        props.setSecret(TEST_SECRET);
        OenexaStatelessAuthFilter filter = new OenexaStatelessAuthFilter(new JwtTokenProvider(props), TEST_SECRET);

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/wallets");
        req.addHeader("X-Oenexa-Sub", "sub-1");
        req.addHeader("X-User-Id", "u@oenexa.io");
        req.addHeader("X-User-Roles", "   ");
        req.addHeader(GatewayTrustVerifier.HEADER_GATEWAY_TIMESTAMP, String.valueOf(now));
        req.addHeader(GatewayTrustVerifier.HEADER_GATEWAY_SIGNATURE, sigSub);

        // When
        filter.doFilter(req, new MockHttpServletResponse(), new MockFilterChain());

        // Then
        assertNotNull(SecurityContextHolder.getContext().getAuthentication());
        assertTrue(SecurityContextHolder.getContext().getAuthentication().getAuthorities().isEmpty());
        SecurityContextHolder.clearContext();
    }
}
