package org.oenexa.security.pqc;

import javax.crypto.BadPaddingException;
import javax.crypto.Cipher;
import javax.crypto.DecapsulateException;
import javax.crypto.KEM;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import java.security.GeneralSecurityException;
import java.security.InvalidKeyException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * Post-Quantum FIPS 203 ML-KEM-768 + AES-256-GCM envelope encryption utility (Java 25 JCA native).
 *
 * <p>Designed for Phase PQC-3 KMS / Vault DEK wrapping and sensitive secret protection at rest
 * against Harvest-Now-Decrypt-Later quantum adversaries.</p>
 *
 * <p>Each envelope uses a fresh encapsulation and a 96-bit IV. The ciphertext includes the
 * 128-bit GCM tag. Callers must supply the same trusted context as AAD on both operations.
 * The AES key stays in the JCA provider abstraction and need not be exportable.</p>
 */
public final class MlKem768EnvelopeCipher {

    public static final String KEM_ALGORITHM = "ML-KEM-768";
    public static final String ENVELOPE_ALGORITHM = "ML-KEM-768+AES-256-GCM";
    private static final String AES_GCM = "AES/GCM/NoPadding";
    // FIPS 203, Table 3. Other ML-KEM parameter sets have different ciphertext sizes.
    private static final int ENCAPSULATION_BYTES = 1_088;
    private static final int AES_KEY_BYTES = 32;
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();

    public record SealedEnvelope(
            String algorithm,
            String encapsulationHex,
            String ivHex,
            String ciphertextHex
    ) {}

    private MlKem768EnvelopeCipher() {
    }

    public static KeyPair generateKeyPair() {
        return withProvider(() -> KeyPairGenerator.getInstance(KEM_ALGORITHM).generateKeyPair());
    }

    public static SealedEnvelope seal(PublicKey recipientPublicKey, byte[] plaintext, byte[] aad) {
        if (recipientPublicKey == null || plaintext == null) {
            throw new IllegalArgumentException("recipientPublicKey and plaintext are required");
        }
        return withProvider(() -> {
            KEM.Encapsulated encapsulated = KEM.getInstance(KEM_ALGORITHM)
                    .newEncapsulator(recipientPublicKey, SECURE_RANDOM)
                    .encapsulate(0, AES_KEY_BYTES, "AES");

            byte[] iv = new byte[GCM_IV_BYTES];
            SECURE_RANDOM.nextBytes(iv);
            byte[] ciphertext = processGcm(Cipher.ENCRYPT_MODE, encapsulated.key(), iv, aad, plaintext);

            return new SealedEnvelope(
                    ENVELOPE_ALGORITHM,
                    HEX.formatHex(encapsulated.encapsulation()),
                    HEX.formatHex(iv),
                    HEX.formatHex(ciphertext)
            );
        });
    }

    public static byte[] open(PrivateKey recipientPrivateKey, SealedEnvelope envelope, byte[] aad) {
        if (recipientPrivateKey == null || envelope == null) {
            throw new IllegalArgumentException("recipientPrivateKey and envelope are required");
        }
        if (!ENVELOPE_ALGORITHM.equals(envelope.algorithm())) {
            throw new IllegalArgumentException("Unsupported envelope algorithm");
        }
        if (envelope.encapsulationHex() == null || envelope.encapsulationHex().length() != ENCAPSULATION_BYTES * 2
                || envelope.ivHex() == null || envelope.ivHex().length() != GCM_IV_BYTES * 2
                || envelope.ciphertextHex() == null || envelope.ciphertextHex().length() < GCM_TAG_BITS / Byte.SIZE * 2) {
            throw new IllegalArgumentException("Invalid ML-KEM-768 envelope field length");
        }
        byte[] encapsulation = HEX.parseHex(envelope.encapsulationHex());
        byte[] iv = HEX.parseHex(envelope.ivHex());
        byte[] ciphertext = HEX.parseHex(envelope.ciphertextHex());
        return withProvider(() -> {
            SecretKey aesKey = KEM.getInstance(KEM_ALGORITHM)
                    .newDecapsulator(recipientPrivateKey)
                    .decapsulate(encapsulation, 0, AES_KEY_BYTES, "AES");
            return processGcm(Cipher.DECRYPT_MODE, aesKey, iv, aad, ciphertext);
        });
    }

    private static byte[] processGcm(int mode, SecretKey key, byte[] iv, byte[] aad, byte[] input)
            throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(AES_GCM);
        cipher.init(mode, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
        if (aad != null && aad.length > 0) {
            cipher.updateAAD(aad);
        }
        return cipher.doFinal(input);
    }

    @FunctionalInterface
    interface ProviderOperation<T> {
        T run() throws GeneralSecurityException;
    }

    static <T> T withProvider(ProviderOperation<T> operation) {
        try {
            return operation.run();
        } catch (InvalidKeyException ex) {
            throw new IllegalArgumentException("A valid ML-KEM-768 recipient key is required", ex);
        } catch (BadPaddingException | DecapsulateException ex) {
            throw new SecurityException("ML-KEM-768 envelope authentication failed", ex);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("ML-KEM-768 envelope provider failure", ex);
        }
    }
}
