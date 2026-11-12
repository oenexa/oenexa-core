package org.oenexa.security.jwt;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.AccountStatus;
import org.oenexa.security.model.UserPrincipal;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collections;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("JwtTokenProvider BDD Test Suite")
class JwtTokenProviderTest {

    private JwtTokenProvider tokenProvider;
    private JwtProperties jwtProperties;
    private UserPrincipal testUser;

    @BeforeEach
    void setUp() {
        // Given: initialized JWT properties and test user principal
        jwtProperties = new JwtProperties();
        jwtProperties.setSecret("super-secret-key-that-is-at-least-256-bits-long-for-hmac-sha-256!");
        jwtProperties.setIssuer("oenexa-test");
        jwtProperties.setAccessTokenExpiration(60000); // 1 min
        jwtProperties.setRefreshTokenExpiration(120000); // 2 mins

        tokenProvider = new JwtTokenProvider(jwtProperties);

        testUser = UserPrincipal.builder()
                .id(100L)
                .uuid(UUID.randomUUID().toString())
                .email("trader@oenexa.io")
                .password("encoded-secret")
                .authorities(Collections.singletonList(new SimpleGrantedAuthority("ROLE_USER")))
                .enabled(true)
                .status(AccountStatus.ACTIVE)
                .build();
    }

    @Test
    @DisplayName("Given valid UserPrincipal, When generateAccessToken is called, Then valid signed JWT containing user identity is produced")
    void testGenerateAccessToken() {
        // When: access token is generated
        String token = tokenProvider.generateAccessToken(testUser);

        // Then: token is valid and parses user identity correctly
        assertNotNull(token);
        assertTrue(tokenProvider.validateToken(token));
        assertEquals("trader@oenexa.io", tokenProvider.getUserIdFromToken(token));
    }

    @Test
    @DisplayName("Given valid UserPrincipal, When generateRefreshToken is called, Then valid signed refresh JWT is produced")
    void testGenerateRefreshToken() {
        // When: refresh token is generated
        String token = tokenProvider.generateRefreshToken(testUser);

        // Then: refresh token validates and preserves identity
        assertNotNull(token);
        assertTrue(tokenProvider.validateToken(token));
        assertEquals("trader@oenexa.io", tokenProvider.getUserIdFromToken(token));
    }

    @Test
    @DisplayName("Given invalid or tampered JWT string, When validateToken is evaluated, Then false is returned")
    void testValidateToken_Invalid() {
        // Given: null, empty, or garbage token strings
        // When & Then: validation fails
        assertFalse(tokenProvider.validateToken(null));
        assertFalse(tokenProvider.validateToken(""));
        assertFalse(tokenProvider.validateToken("invalid.jwt.token"));

        // Given: valid token that was tampered
        String token = tokenProvider.generateAccessToken(testUser);
        String tamperedToken = token + "corrupted";

        // When & Then: validation detects tampering and returns false
        assertFalse(tokenProvider.validateToken(tamperedToken));
    }

    @Test
    @DisplayName("Given expired JWT token, When validateToken is evaluated, Then false is returned")
    void testValidateToken_Expired() {
        // Given: token generated with negative expiration
        jwtProperties.setAccessTokenExpiration(-1000);
        String expiredToken = tokenProvider.generateAccessToken(testUser);

        // When & Then: validation detects expiration and returns false
        assertFalse(tokenProvider.validateToken(expiredToken));
    }

    @Test
    @DisplayName("Given asymmetric RS256 enabled, When generating tokens and exporting JWKS, Then RS256 token validates with dual legacy HS256 fallback and JWKS contains kid")
    void testAsymmetricRs256AndJwksWithDualValidation() {
        JwtProperties rsaProps = new JwtProperties();
        rsaProps.setIssuer("https://id.oenexa.com");
        rsaProps.setAudience("oenexa-api");
        rsaProps.setKeyId("oenexa-id-k1");
        rsaProps.setAsymmetricEnabled(true);
        rsaProps.setSecret("super-secret-key-that-is-at-least-256-bits-long-for-hmac-sha-256!");
        rsaProps.setAllowLegacyHs256(true);

        JwtTokenProvider rsaProvider = new JwtTokenProvider(rsaProps);
        UserPrincipal richUser = UserPrincipal.builder()
                .id(77L)
                .uuid("usr-uuid-77")
                .email("unified@oenexa.com")
                .authorities(java.util.List.of(new SimpleGrantedAuthority("ROLE_USER"), new SimpleGrantedAuthority("ROLE_TRADER")))
                .kycTier("TIER2")
                .amr(java.util.List.of("pwd", "totp"))
                .enabled(true)
                .status(AccountStatus.ACTIVE)
                .build();

        String rs256Token = rsaProvider.generateAccessToken(richUser);
        assertTrue(rsaProvider.validateToken(rs256Token));
        assertEquals("unified@oenexa.com", rsaProvider.getUserIdFromToken(rs256Token));
        assertEquals("usr-uuid-77", rsaProvider.getSubjectUuidFromToken(rs256Token));
        assertEquals(java.util.List.of("ROLE_USER", "ROLE_TRADER"), rsaProvider.getRolesFromToken(rs256Token));
        assertEquals("TIER2", rsaProvider.getKycTierFromToken(rs256Token));

        var jwks = rsaProvider.getJwkSet();
        @SuppressWarnings("unchecked")
        var keys = (java.util.List<java.util.Map<String, Object>>) jwks.get("keys");
        assertEquals(1, keys.size());
        assertEquals("RSA", keys.get(0).get("kty"));
        assertEquals("RS256", keys.get(0).get("alg"));
        assertEquals("oenexa-id-k1", keys.get(0).get("kid"));
        assertNotNull(keys.get(0).get("n"));
        assertNotNull(keys.get(0).get("e"));

        // Dual-validation: legacy HS256 token from existing secret is still accepted
        String legacyHs256Token = tokenProvider.generateAccessToken(testUser);
        assertTrue(rsaProvider.validateToken(legacyHs256Token));
    }
}
