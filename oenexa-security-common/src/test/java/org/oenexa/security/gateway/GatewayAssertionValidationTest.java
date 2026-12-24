package org.oenexa.security.gateway;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import javax.crypto.SecretKey;
import java.security.InvalidKeyException;
import java.security.SecureRandom;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GatewayAssertionValidationTest {
    @Test
    @DisplayName("Given a key the JCA provider cannot use, When signing a gateway assertion, Then the signer fails closed")
    void reportsUnusableKey() {
        // Given
        SecretKey unavailable = new SecretKey() {
            @Override
            public String getAlgorithm() {
                return "HmacSHA256";
            }

            @Override
            public String getFormat() {
                return null;
            }

            @Override
            public byte[] getEncoded() {
                return null;
            }
        };

        // When
        Executable signing = () -> GatewayTrustVerifier.signCanonicalPayload("subject|||0", unavailable);

        // Then
        IllegalStateException failure = assertThrows(IllegalStateException.class, signing);
        assertInstanceOf(InvalidKeyException.class, failure.getCause());
    }

    @Test
    @DisplayName("Given no shared secret, When signing or checking an identity assertion, Then the gateway rejects it")
    void rejectsMissingTrustSecret() {
        // Given
        long now = System.currentTimeMillis();

        // When
        Executable signing = () -> GatewayTrustVerifier.signIdentityHeaders("subject", null, null, now, null);
        boolean accepted = GatewayTrustVerifier.verifyIdentityHeaders(
                "subject", null, null, Long.toString(now), "invalid", null, now);

        // Then
        assertThrows(IllegalArgumentException.class, signing);
        assertFalse(accepted);
    }

    @Test
    @DisplayName("Given a signed identity, When a required assertion header is blank, Then the gateway rejects it")
    void rejectsBlankProofHeaders() {
        // Given
        String secret = HexFormat.of().formatHex(new SecureRandom().generateSeed(32));
        long now = System.currentTimeMillis();
        String signature = GatewayTrustVerifier.signIdentityHeaders("subject", null, null, now, secret);

        // When
        boolean missingSignature = GatewayTrustVerifier.verifyIdentityHeaders(
                "subject", null, null, Long.toString(now), " ", secret, now);
        boolean missingTimestamp = GatewayTrustVerifier.verifyIdentityHeaders(
                "subject", null, null, " ", signature, secret, now);

        // Then
        assertFalse(missingSignature);
        assertFalse(missingTimestamp);
    }
}
