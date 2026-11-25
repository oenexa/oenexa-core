package org.oenexa.security.jwt;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.AccountStatus;
import org.oenexa.security.config.SecurityConstants;
import org.oenexa.security.gateway.GatewayTrustVerifier;
import org.oenexa.security.model.UserPrincipal;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("OenexaStatelessAuthFilter BDD Test Suite")
class OenexaStatelessAuthFilterTest {

    private static final String GATEWAY_SECRET = "oenexa-gateway-trust-test-secret-256bits";

    private JwtTokenProvider tokenProvider;
    private OenexaStatelessAuthFilter filter;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;
    private RecordingChain chain;

    static class RecordingChain implements FilterChain {
        int calls = 0;

        @Override
        public void doFilter(ServletRequest req, ServletResponse res) {
            calls++;
        }
    }

    @BeforeEach
    void setUp() {
        JwtProperties props = new JwtProperties();
        props.setSecret("923d838b93992b8d0300a6e031e42c23576311a3d90f23b7b590e8c1874989e2");
        props.setAccessTokenExpiration(60000);
        props.setRefreshTokenExpiration(120000);
        tokenProvider = new JwtTokenProvider(props);
        filter = new OenexaStatelessAuthFilter(tokenProvider, GATEWAY_SECRET);
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
        chain = new RecordingChain();
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Given valid Bearer access JWT, When filter executes, Then populate SecurityContext from claims")
    void testBearerAccessTokenAuthentication() throws Exception {
        // Given
        UserPrincipal user = UserPrincipal.builder()
                .id(1L)
                .uuid("sub-101")
                .email("trader@oenexa.com")
                .kycTier("TIER3")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_USER")))
                .status(AccountStatus.ACTIVE)
                .build();
        String jwt = tokenProvider.generateAccessToken(user);
        request.addHeader(SecurityConstants.HEADER_STRING, SecurityConstants.TOKEN_PREFIX + jwt);

        // When
        filter.doFilterInternal(request, response, chain);

        // Then
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals("trader@oenexa.com", auth.getName());
        assertEquals(1, chain.calls);
    }

    @Test
    @DisplayName("Given refresh JWT or malformed JWT, When filter executes, Then reject authentication")
    void testRejectsRefreshAndMalformedJwt() throws Exception {
        // Given
        UserPrincipal user = UserPrincipal.builder().id(1L).uuid("u").email("u@oenexa.com").build();
        String refresh = tokenProvider.generateRefreshToken(user);
        request.addHeader(SecurityConstants.HEADER_STRING, SecurityConstants.TOKEN_PREFIX + refresh);

        // When
        filter.doFilterInternal(request, response, chain);

        // Then
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        // Malformed bearer header
        MockHttpServletRequest badReq = new MockHttpServletRequest();
        badReq.addHeader(SecurityConstants.HEADER_STRING, SecurityConstants.TOKEN_PREFIX + "not-a-jwt");
        filter.doFilterInternal(badReq, response, chain);
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        // Non-bearer header & null provider filter
        MockHttpServletRequest basicReq = new MockHttpServletRequest();
        basicReq.addHeader(SecurityConstants.HEADER_STRING, "Basic dXNlcjpwYXNz");
        OenexaStatelessAuthFilter headerOnlyFilter = new OenexaStatelessAuthFilter(null, GATEWAY_SECRET);
        headerOnlyFilter.doFilterInternal(basicReq, response, chain);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    @DisplayName("Given signed gateway headers, When verified within window, Then authenticate principal and reject unsigned spoofed headers")
    void testGatewaySignedAndUnsignedHeaders() throws Exception {
        // Given: unsigned spoofed headers
        request.addHeader("X-Oenexa-Sub", "spoofed-sub");
        request.addHeader("X-User-Roles", "ROLE_ADMIN");

        // When
        filter.doFilterInternal(request, response, chain);

        // Then
        assertNull(SecurityContextHolder.getContext().getAuthentication());

        // Given: validly signed headers with roles
        long now = System.currentTimeMillis();
        String sig = GatewayTrustVerifier.signIdentityHeaders(
                "sub-gw-1", "gw@oenexa.com", "ROLE_USER, ROLE_ADMIN", now, GATEWAY_SECRET);
        MockHttpServletRequest signedReq = new MockHttpServletRequest();
        signedReq.addHeader("X-Oenexa-Sub", "sub-gw-1");
        signedReq.addHeader("X-User-Id", "gw@oenexa.com");
        signedReq.addHeader("X-User-Roles", "ROLE_USER, ROLE_ADMIN");
        signedReq.addHeader("X-Oenexa-Kyc-Tier", "TIER2");
        signedReq.addHeader(GatewayTrustVerifier.HEADER_GATEWAY_TIMESTAMP, String.valueOf(now));
        signedReq.addHeader(GatewayTrustVerifier.HEADER_GATEWAY_SIGNATURE, sig);

        // When
        filter.doFilterInternal(signedReq, response, chain);

        // Then
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals("gw@oenexa.com", auth.getName());
        assertEquals(2, auth.getAuthorities().size());

        // Fallback email = sub when X-User-Id blank & roles blank
        SecurityContextHolder.clearContext();
        String sigNoRoles = GatewayTrustVerifier.signIdentityHeaders("sub-only", "  ", "  ", now, GATEWAY_SECRET);
        MockHttpServletRequest subOnlyReq = new MockHttpServletRequest();
        subOnlyReq.addHeader("X-Oenexa-Sub", "sub-only");
        subOnlyReq.addHeader("X-User-Id", "  ");
        subOnlyReq.addHeader("X-User-Roles", "  ");
        subOnlyReq.addHeader(GatewayTrustVerifier.HEADER_GATEWAY_TIMESTAMP, String.valueOf(now));
        subOnlyReq.addHeader(GatewayTrustVerifier.HEADER_GATEWAY_SIGNATURE, sigNoRoles);
        filter.doFilterInternal(subOnlyReq, response, chain);
        assertEquals("sub-only", SecurityContextHolder.getContext().getAuthentication().getName());
    }

    @Test
    @DisplayName("Given already authenticated SecurityContext or throwing provider, When filter runs, Then preserves context and catches error")
    void testAlreadyAuthenticatedAndExceptionPath() throws Exception {
        // Given: already authenticated
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("existing", null, List.of()));

        // When
        filter.doFilterInternal(request, response, chain);

        // Then
        assertEquals("existing", SecurityContextHolder.getContext().getAuthentication().getName());

        // Given: throwing JwtTokenProvider
        SecurityContextHolder.clearContext();
        JwtProperties props = new JwtProperties();
        props.setSecret("923d838b93992b8d0300a6e031e42c23576311a3d90f23b7b590e8c1874989e2");
        JwtTokenProvider throwingProvider = new JwtTokenProvider(props) {
            @Override
            public boolean validateToken(String token) {
                throw new IllegalStateException("Key rotation error");
            }
        };
        OenexaStatelessAuthFilter throwingFilter = new OenexaStatelessAuthFilter(throwingProvider, GATEWAY_SECRET);
        request.addHeader(SecurityConstants.HEADER_STRING, SecurityConstants.TOKEN_PREFIX + "some.jwt.token");
        throwingFilter.doFilterInternal(request, response, chain);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }
}
