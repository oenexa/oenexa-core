package org.oenexa.common.util;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Authenticated AES-256-GCM encryption helper for secrets, API credentials, and sensitive fields at rest.
 */
public final class AesEncryptionUtils {

    private static final String ALGORITHM = "AES";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH_BYTES = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final String VERSION_PREFIX = "v1:";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private AesEncryptionUtils() {
    }

    /**
     * Derives a deterministic 256-bit AES key from a configured master key or passphrase using SHA-256.
     */
    public static SecretKey deriveKey256(String masterSecret) {
        return deriveKey256(masterSecret, "SHA-256");
    }

    static SecretKey deriveKey256(String masterSecret, String digestAlgorithm) {
        if (masterSecret == null || masterSecret.isBlank()) {
            throw new IllegalArgumentException("Master encryption secret must not be blank");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance(digestAlgorithm);
            byte[] keyBytes = digest.digest(masterSecret.getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(keyBytes, ALGORITHM);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to derive AES-256 key", ex);
        }
    }

    /**
     * Encrypts UTF-8 plaintext using AES-256-GCM and a fresh 96-bit random IV.
     */
    public static String encrypt(String plaintext, String masterSecret) {
        return encrypt(plaintext, masterSecret, TRANSFORMATION);
    }

    static String encrypt(String plaintext, String masterSecret, String transformation) {
        if (plaintext == null) {
            throw new IllegalArgumentException("Plaintext must not be null");
        }
        SecretKey key = deriveKey256(masterSecret);
        try {
            byte[] iv = new byte[IV_LENGTH_BYTES];
            SECURE_RANDOM.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(transformation);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));

            byte[] combined = ByteBuffer.allocate(iv.length + ciphertext.length)
                    .put(iv)
                    .put(ciphertext)
                    .array();
            return VERSION_PREFIX + Base64.getEncoder().encodeToString(combined);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("AES-GCM encryption failure", ex);
        }
    }

    /**
     * Decrypts a versioned AES-256-GCM payload produced by {@link #encrypt(String, String)}.
     */
    public static String decrypt(String encryptedPayload, String masterSecret) {
        if (encryptedPayload == null || !encryptedPayload.startsWith(VERSION_PREFIX)) {
            throw new IllegalArgumentException("Encrypted payload must be a valid v1 AES-GCM payload");
        }
        SecretKey key = deriveKey256(masterSecret);
        byte[] decoded = Base64.getDecoder().decode(encryptedPayload.substring(VERSION_PREFIX.length()));
        if (decoded.length <= IV_LENGTH_BYTES) {
            throw new IllegalArgumentException("Encrypted payload is too short");
        }
        try {
            byte[] iv = new byte[IV_LENGTH_BYTES];
            byte[] ciphertext = new byte[decoded.length - IV_LENGTH_BYTES];
            System.arraycopy(decoded, 0, iv, 0, IV_LENGTH_BYTES);
            System.arraycopy(decoded, IV_LENGTH_BYTES, ciphertext, 0, ciphertext.length);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_LENGTH_BITS, iv));
            byte[] plain = cipher.doFinal(ciphertext);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("AES-GCM decryption or authentication tag verification failed", ex);
        }
    }
}
