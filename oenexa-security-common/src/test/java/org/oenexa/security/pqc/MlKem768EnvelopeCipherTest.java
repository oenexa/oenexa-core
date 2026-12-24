package org.oenexa.security.pqc;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.oenexa.security.pqc.MlKem768EnvelopeCipher.SealedEnvelope;

import javax.crypto.KEM;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase PQC-3 MlKem768EnvelopeCipher BDD Test Suite")
class MlKem768EnvelopeCipherTest {

    @Test
    @DisplayName("Given Java 25 ML-KEM-768 keypair, When sealing and opening secret with AAD, Then recovers exact plaintext and rejects tampered AAD or wrong key")
    void givenMlKem768KeyPair_whenSealingAndOpening_thenRoundTripsAndEnforcesIntegrity() {
        // Given
        KeyPair kp = MlKem768EnvelopeCipher.generateKeyPair();
        KeyPair otherKp = MlKem768EnvelopeCipher.generateKeyPair();
        byte[] secretDek = new byte[32];
        byte[] aad = "vault:key:v1".getBytes(StandardCharsets.UTF_8);

        // When
        SealedEnvelope env = MlKem768EnvelopeCipher.seal(kp.getPublic(), secretDek, aad);
        byte[] recovered = MlKem768EnvelopeCipher.open(kp.getPrivate(), env, aad);

        // Then
        assertEquals(MlKem768EnvelopeCipher.ENVELOPE_ALGORITHM, env.algorithm());
        assertEquals(1_088 * 2, env.encapsulationHex().length());
        assertEquals(12 * 2, env.ivHex().length());
        assertEquals((secretDek.length + 16) * 2, env.ciphertextHex().length());
        assertArrayEquals(secretDek, recovered);

        // Seal/open without AAD
        SealedEnvelope envNoAad = MlKem768EnvelopeCipher.seal(kp.getPublic(), secretDek, null);
        assertArrayEquals(secretDek, MlKem768EnvelopeCipher.open(kp.getPrivate(), envNoAad, new byte[0]));

        // Tampered AAD must fail authentication
        assertThrows(SecurityException.class, () ->
                MlKem768EnvelopeCipher.open(kp.getPrivate(), env, "wrong-aad".getBytes(StandardCharsets.UTF_8)));

        // Wrong recipient key must fail decryption
        assertThrows(SecurityException.class, () ->
                MlKem768EnvelopeCipher.open(otherKp.getPrivate(), env, aad));
    }

    @Test
    @DisplayName("Given null or unsupported envelope arguments, When invoking seal or open, Then throws IllegalArgumentException")
    void givenInvalidArguments_whenInvoked_thenThrowsIllegalArgument() {
        // Given
        KeyPair kp = MlKem768EnvelopeCipher.generateKeyPair();
        SealedEnvelope badAlg = new SealedEnvelope("RSA-OAEP", "00", "00", "00");

        // When
        Executable missingPublicKey = () -> MlKem768EnvelopeCipher.seal(null, new byte[1], null);

        // Then
        assertThrows(IllegalArgumentException.class, missingPublicKey);
        assertThrows(IllegalArgumentException.class, () -> MlKem768EnvelopeCipher.seal(kp.getPublic(), null, null));
        assertThrows(IllegalArgumentException.class, () -> MlKem768EnvelopeCipher.open(null, badAlg, null));
        assertThrows(IllegalArgumentException.class, () -> MlKem768EnvelopeCipher.open(kp.getPrivate(), null, null));
        assertThrows(IllegalArgumentException.class, () -> MlKem768EnvelopeCipher.open(kp.getPrivate(), badAlg, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ML-KEM-512", "ML-KEM-1024", "Ed25519"})
    @DisplayName("Given another parameter set or key type, When sealing or opening, Then only ML-KEM-768 keys are accepted")
    void rejectsOtherKeyTypes(String algorithm) throws Exception {
        // Given
        KeyPair other = KeyPairGenerator.getInstance(algorithm).generateKeyPair();
        KeyPair recipient = MlKem768EnvelopeCipher.generateKeyPair();
        SealedEnvelope envelope = MlKem768EnvelopeCipher.seal(recipient.getPublic(), new byte[0], new byte[0]);

        // When
        Executable seal = () -> MlKem768EnvelopeCipher.seal(other.getPublic(), new byte[0], null);
        Executable open = () -> MlKem768EnvelopeCipher.open(other.getPrivate(), envelope, null);

        // Then
        assertThrows(IllegalArgumentException.class, seal);
        assertThrows(IllegalArgumentException.class, open);
        assertArrayEquals(new byte[0], MlKem768EnvelopeCipher.open(recipient.getPrivate(), envelope, null));
    }

    @Test
    @DisplayName("Given invalid encapsulation, IV or tag encoding, When opening an envelope, Then malformed fields are rejected")
    void rejectsMalformedEnvelopeFields() {
        // Given
        KeyPair recipient = MlKem768EnvelopeCipher.generateKeyPair();
        SealedEnvelope envelope = MlKem768EnvelopeCipher.seal(recipient.getPublic(), new byte[0], null);
        String alg = envelope.algorithm();
        String kem = envelope.encapsulationHex();
        String iv = envelope.ivHex();
        String tag = envelope.ciphertextHex();

        // When
        List<SealedEnvelope> invalid = List.of(
                new SealedEnvelope(alg, null, iv, tag),
                new SealedEnvelope(alg, kem.substring(2), iv, tag),
                new SealedEnvelope(alg, kem + "00", iv, tag),
                new SealedEnvelope(alg, "zz" + kem.substring(2), iv, tag),
                new SealedEnvelope(alg, kem, null, tag),
                new SealedEnvelope(alg, kem, iv.substring(2), tag),
                new SealedEnvelope(alg, kem, iv + "00", tag),
                new SealedEnvelope(alg, kem, iv, null),
                new SealedEnvelope(alg, kem, iv, tag.substring(2)),
                new SealedEnvelope(alg, kem, iv, tag + "0"));

        // Then
        assertAll(invalid.stream().map(value -> () -> assertThrows(IllegalArgumentException.class,
                () -> MlKem768EnvelopeCipher.open(recipient.getPrivate(), value, null))));
    }

    @Test
    @DisplayName("Given altered encapsulation, IV or ciphertext, When opening a well-formed envelope, Then authentication fails")
    void rejectsTamperedEnvelope() {
        // Given
        KeyPair recipient = MlKem768EnvelopeCipher.generateKeyPair();
        SealedEnvelope envelope = MlKem768EnvelopeCipher.seal(recipient.getPublic(), new byte[16], null);
        String alg = envelope.algorithm();
        String kem = envelope.encapsulationHex();
        String iv = envelope.ivHex();
        String ciphertext = envelope.ciphertextHex();

        // When
        List<SealedEnvelope> tampered = List.of(
                new SealedEnvelope(alg, changeFirstDigit(kem), iv, ciphertext),
                new SealedEnvelope(alg, kem, changeFirstDigit(iv), ciphertext),
                new SealedEnvelope(alg, kem, iv, changeFirstDigit(ciphertext)));

        // Then
        assertAll(tampered.stream().map(value -> () -> assertThrows(SecurityException.class,
                () -> MlKem768EnvelopeCipher.open(recipient.getPrivate(), value, null))));
    }

    @Test
    @DisplayName("Given an unavailable JCA algorithm, When initializing the provider, Then the cipher fails without fallback")
    void reportsProviderFailure() {
        // Given
        String unavailable = "missing-kem";

        // When
        Executable initialize = () -> MlKem768EnvelopeCipher.withProvider(() -> KEM.getInstance(unavailable));

        // Then
        IllegalStateException failure = assertThrows(IllegalStateException.class, initialize);
        assertInstanceOf(NoSuchAlgorithmException.class, failure.getCause());
    }

    private static String changeFirstDigit(String hex) {
        return (hex.startsWith("0") ? "1" : "0") + hex.substring(1);
    }
}
