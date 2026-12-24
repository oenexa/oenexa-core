package org.oenexa.security.pqc;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("PQC wallet address verifier BDD test suite")
class PqcWalletAddressVerifierTest {

    private static final String SEQUENTIAL_RAW_KEY = "0x" + sequentialHex(
            PqcWalletAddressVerifier.ML_DSA_65_PUBLIC_KEY_BYTES);
    private static final String SEQUENTIAL_RAW_KEY_ADDRESS =
            "0x0b1a81a696b4f9d26e2ae7f123b2fa81a30a2c327dad8fe112301f4f79bb5e30";

    @Test
    @DisplayName("Given a canonical correctly sized raw key value, When its ONXC address is derived, Then it uses the FIPS 202 SHA3-256 binding")
    void derivesCanonicalOnxcAddressFromRawKeyValue() {
        // Given
        String publicKeyHex = SEQUENTIAL_RAW_KEY;

        // When
        String address = PqcWalletAddressVerifier.deriveCanonicalAddress(publicKeyHex);

        // Then
        assertEquals(SEQUENTIAL_RAW_KEY_ADDRESS, address);
        assertTrue(PqcWalletAddressVerifier.hasMatchingAddressBinding(
                publicKeyHex,
                address,
                PqcWalletAddressVerifier.ML_DSA_65,
                PqcWalletAddressVerifier.BINDING_VERSION_V1));
    }

    @Test
    @DisplayName("Given a matching canonical ML-DSA-65 binding, When it is verified, Then the verifier accepts it")
    void acceptsMatchingCanonicalMlDsa65Binding() {
        // Given
        String publicKeyHex = SEQUENTIAL_RAW_KEY.substring(2);

        // When
        String address = PqcWalletAddressVerifier.deriveCanonicalAddress(publicKeyHex);

        // Then
        assertDoesNotThrow(() -> PqcWalletAddressVerifier.verifyAddressBinding(
                publicKeyHex,
                address,
                PqcWalletAddressVerifier.ML_DSA_65,
                PqcWalletAddressVerifier.BINDING_VERSION_V1));
        assertTrue(PqcWalletAddressVerifier.isCanonicalAddress(address));
    }

    @Test
    @DisplayName("Given malformed keys, addresses, algorithms, or binding versions, When a PQC binding is checked, Then it is rejected without a permissive fallback")
    void rejectsMalformedOrUnsupportedPqcBindingInputs() {
        // Given
        String validAddress = SEQUENTIAL_RAW_KEY_ADDRESS;

        // When
        boolean wrongAddressAccepted = PqcWalletAddressVerifier.hasMatchingAddressBinding(
                SEQUENTIAL_RAW_KEY,
                "0x" + "0".repeat(64),
                PqcWalletAddressVerifier.ML_DSA_65,
                PqcWalletAddressVerifier.BINDING_VERSION_V1);

        // Then
        assertFalse(wrongAddressAccepted);
        assertFalse(PqcWalletAddressVerifier.isCanonicalAddress(null));
        assertFalse(PqcWalletAddressVerifier.isCanonicalAddress("0xdeadbeef"));
        assertThrows(IllegalArgumentException.class, () -> PqcWalletAddressVerifier.deriveCanonicalAddress(
                "A".repeat(PqcWalletAddressVerifier.ML_DSA_65_PUBLIC_KEY_BYTES * 2)));
        assertFalse(PqcWalletAddressVerifier.isCanonicalAddress("0X" + "0".repeat(64)));
        assertFalse(PqcWalletAddressVerifier.isCanonicalAddress("0x" + "A".repeat(64)));
        assertThrows(IllegalArgumentException.class, () -> PqcWalletAddressVerifier.deriveCanonicalAddress(null));
        assertThrows(IllegalArgumentException.class, () -> PqcWalletAddressVerifier.deriveCanonicalAddress("0X" + "0".repeat(3904)));
        assertThrows(IllegalArgumentException.class, () -> PqcWalletAddressVerifier.deriveCanonicalAddress("0x" + "0".repeat(3902)));
        assertThrows(IllegalArgumentException.class, () -> PqcWalletAddressVerifier.verifyAddressBinding(
                SEQUENTIAL_RAW_KEY,
                "0x" + "A".repeat(64),
                PqcWalletAddressVerifier.ML_DSA_65,
                PqcWalletAddressVerifier.BINDING_VERSION_V1));
        assertThrows(IllegalArgumentException.class, () -> PqcWalletAddressVerifier.verifyAddressBinding(
                SEQUENTIAL_RAW_KEY,
                validAddress,
                "ML-DSA-44",
                PqcWalletAddressVerifier.BINDING_VERSION_V1));
        assertThrows(IllegalArgumentException.class, () -> PqcWalletAddressVerifier.verifyAddressBinding(
                SEQUENTIAL_RAW_KEY,
                validAddress,
                PqcWalletAddressVerifier.ML_DSA_65,
                "v2"));
    }

    @Test
    @DisplayName("Given an unavailable digest provider, When the verifier computes a digest, Then it fails closed")
    void failsClosedWhenDigestProviderIsUnavailable() {
        // Given
        byte[] publicKey = new byte[PqcWalletAddressVerifier.ML_DSA_65_PUBLIC_KEY_BYTES];

        // When / Then
        assertThrows(IllegalArgumentException.class, () -> PqcWalletAddressVerifier.digest(null, "SHA3-256"));
        assertThrows(IllegalStateException.class, () -> PqcWalletAddressVerifier.digest(publicKey, "not-a-digest"));
    }

    private static String sequentialHex(int length) {
        StringBuilder builder = new StringBuilder(length * 2);
        for (int index = 0; index < length; index++) {
            builder.append(String.format("%02x", index & 0xff));
        }
        return builder.toString();
    }
}
