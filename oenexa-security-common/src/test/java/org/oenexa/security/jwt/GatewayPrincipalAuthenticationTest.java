package org.oenexa.security.jwt;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.oenexa.security.gateway.GatewayTrustVerifier;
import org.oenexa.security.model.UserPrincipal;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GatewayPrincipalAuthenticationTest {
    @BeforeEach
    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {" , ROLE_USER,  , "})
    @DisplayName("Given a signed subject without a user ID, When roles are missing or sparse, Then only nonempty signed roles apply")
    void authenticatesOnlySignedSubjectAndRoles(String roles) throws Exception {
        // Given
        String secret = HexFormat.of().formatHex(new SecureRandom().generateSeed(32));
        String subject = "wallet-subject";
        long now = System.currentTimeMillis();
        String signature = GatewayTrustVerifier.signIdentityHeaders(subject, null, roles, now, secret);
        OenexaStatelessAuthFilter filter = new OenexaStatelessAuthFilter(new JwtTokenProvider(new JwtProperties()), secret);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Unsupported");
        request.addHeader("X-Oenexa-Sub", subject);
        if (roles != null) {
            request.addHeader("X-User-Roles", roles);
        }
        request.addHeader(GatewayTrustVerifier.HEADER_GATEWAY_TIMESTAMP, Long.toString(now));
        request.addHeader(GatewayTrustVerifier.HEADER_GATEWAY_SIGNATURE, signature);

        // When
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        // Then
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        assertTrue(authentication.isAuthenticated());
        UserPrincipal principal = assertInstanceOf(UserPrincipal.class, authentication.getPrincipal());
        assertEquals(subject, principal.getUuid());
        assertEquals(subject, principal.getUsername());
        assertEquals(roles == null ? List.of() : List.of("ROLE_USER"),
                authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList());
    }
}
