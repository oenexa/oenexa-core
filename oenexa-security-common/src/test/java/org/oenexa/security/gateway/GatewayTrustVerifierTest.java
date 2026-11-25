package org.oenexa.security.gateway;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("GatewayTrustVerifier BDD Test Suite")
class GatewayTrustVerifierTest {

    private static final String TRUST_SECRET = "oenexa-internal-gateway-hmac-secret-test-key";

    @Test
    @DisplayName("Given valid identity headers and timestamp, When signed and verified within window, Then verification succeeds")
    void testSignAndVerify_ValidHeaders() {
        // Given
        long now = 1_700_000_000_000L;
        String sig = GatewayTrustVerifier.signIdentityHeaders(
                "sub-123", "trader@oenexa.io", "ROLE_USER,ROLE_TRADER", now, TRUST_SECRET);

        // When
        boolean valid = GatewayTrustVerifier.verifyIdentityHeaders(
                "sub-123", "trader@oenexa.io", "ROLE_USER,ROLE_TRADER",
                String.valueOf(now), sig, TRUST_SECRET, now + 60_000L);

        // Then
        assertTrue(valid);
    }

    @Test
    @DisplayName("Given tampered roles, expired timestamp, or malformed inputs, When verified, Then verification fails closed")
    void testVerify_TamperedExpiredAndInvalidInputs() {
        // Given
        long now = 1_700_000_000_000L;
        String sig = GatewayTrustVerifier.signIdentityHeaders("sub-123", "trader@oenexa.io", "ROLE_USER", now, TRUST_SECRET);

        // When & Then
        assertFalse(GatewayTrustVerifier.verifyIdentityHeaders(
                "sub-123", "trader@oenexa.io", "ROLE_ADMIN", String.valueOf(now), sig, TRUST_SECRET, now));
        assertFalse(GatewayTrustVerifier.verifyIdentityHeaders(
                "sub-123", "trader@oenexa.io", "ROLE_USER", String.valueOf(now), sig, TRUST_SECRET, now + 400_000L));
        assertFalse(GatewayTrustVerifier.verifyIdentityHeaders(
                "sub-123", "trader@oenexa.io", "ROLE_USER", "not-a-number", sig, TRUST_SECRET, now));
        assertFalse(GatewayTrustVerifier.verifyIdentityHeaders(
                "", "", "ROLE_USER", String.valueOf(now), sig, TRUST_SECRET, now));
        assertFalse(GatewayTrustVerifier.verifyIdentityHeaders(
                null, "trader@oenexa.io", null, String.valueOf(now), "bad-sig", TRUST_SECRET, now));
        assertFalse(GatewayTrustVerifier.verifyIdentityHeaders(
                "sub-123", null, "ROLE_USER", null, sig, TRUST_SECRET, now));
        assertFalse(GatewayTrustVerifier.verifyIdentityHeaders(
                "sub-123", "trader@oenexa.io", "ROLE_USER", String.valueOf(now), null, TRUST_SECRET, now));
        assertFalse(GatewayTrustVerifier.verifyIdentityHeaders(
                "sub-123", "trader@oenexa.io", "ROLE_USER", String.valueOf(now), sig, "  ", now));
        assertThrows(IllegalArgumentException.class,
                () -> GatewayTrustVerifier.signIdentityHeaders("s", "u", "r", now, "  "));
    }
}
