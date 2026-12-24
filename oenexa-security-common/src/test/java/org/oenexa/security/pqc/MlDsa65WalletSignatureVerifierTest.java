package org.oenexa.security.pqc;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class MlDsa65WalletSignatureVerifierTest {
    private final MlDsa65WalletSignatureVerifier verifier = new MlDsa65WalletSignatureVerifier();

    static Properties nodeProof() throws IOException {
        var proof = new Properties();
        try (var input = MlDsa65WalletSignatureVerifierTest.class.getResourceAsStream("/pqc/node-binding-v1.properties")) {
            assertNotNull(input);
            proof.load(input);
        }
        return proof;
    }

    @Test
    @DisplayName("Given a signed Go wallet challenge, When Java verifies the exact bytes, Then only the original proof and address match")
    void verifiesNodeProof() throws Exception {
        // Given
        var proof = nodeProof();
        String key = proof.getProperty("publicKeyHex");
        String message = proof.getProperty("challengeMessage");
        String signature = proof.getProperty("signatureHex");

        // When
        boolean accepted = verifier.verify(key, message, signature);

        // Then
        assertTrue(accepted);
        assertEquals(proof.getProperty("address"), PqcWalletAddressVerifier.deriveCanonicalAddress(key));
        assertTrue(verifier.verify(key.substring(2), message, signature.substring(2)));
        assertFalse(verifier.verify(key, message + "0", signature));
        assertFalse(verifier.verify(key, message, changedByte(signature)));
        assertFalse(verifier.verify(changedByte(key), message, signature));
    }

    @Test
    @DisplayName("Given malformed input or a different domain, When a wallet proof is checked, Then verification fails closed")
    void rejectsMalformedInputs() throws Exception {
        // Given
        var proof = nodeProof();
        String key = proof.getProperty("publicKeyHex");
        String message = proof.getProperty("challengeMessage");
        String signature = proof.getProperty("signatureHex");

        // When
        boolean wrongDomain = verifier.verify(key, "OENEXA:TRANSFER:v1:payload", signature);

        // Then
        assertFalse(wrongDomain);
        assertFalse(verifier.verify(key, null, signature));
        assertFalse(verifier.verify(key, PqcWalletBindingChallengeService.DOMAIN_PREFIX + ":", signature));
        assertFalse(verifier.verify(null, message, signature));
        assertFalse(verifier.verify(key, message, null));
        assertFalse(verifier.verify(key, message, signature.substring(4)));
        assertFalse(verifier.verify(key, message, "0xZZ" + signature.substring(4)));
        assertFalse(verifier.verify(key, message, signature.toUpperCase(java.util.Locale.ROOT)));
    }

    private static String changedByte(String value) {
        return "0x" + (value.charAt(2) == '0' ? '1' : '0') + value.substring(3);
    }
}
