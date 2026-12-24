package org.oenexa.common.util;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Cryptographic digest, HMAC, constant-time comparison, and CSPRNG token helpers.
 */
public class CryptoUtils {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    public static String sha256(String input) {
        return hash(input, "SHA-256");
    }

    public static String sha3_256(String input) {
        return hash(input, "SHA3-256");
    }

    static String hash(String input, String algorithm) {
        if (input == null) {
            throw new IllegalArgumentException("Hash input must not be null");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance(algorithm);
            byte[] encodedHash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(encodedHash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not found", ex);
        }
    }

    public static String hmacSha256(String payload, String secret) {
        return hmac(payload, secret, "HmacSHA256");
    }

    static String hmac(String payload, String secret, String algorithm) {
        if (payload == null || secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("Payload and non-blank secret are required for HMAC-SHA256");
        }
        try {
            Mac mac = Mac.getInstance(algorithm);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), algorithm));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HmacSHA256 computation failure", ex);
        }
    }

    public static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8)
        );
    }

    public static String generateRandomToken(int byteLength) {
        if (byteLength <= 0) {
            throw new IllegalArgumentException("byteLength must be positive");
        }
        byte[] bytes = new byte[byteLength];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static byte[] hkdfSha3_256(byte[] ikm, byte[] salt, byte[] info, int outputLength) {
        if (ikm == null || ikm.length == 0) {
            throw new IllegalArgumentException("ikm must not be empty");
        }
        if (outputLength <= 0 || outputLength > 255 * 32) {
            throw new IllegalArgumentException("outputLength must be between 1 and 8160 bytes");
        }
        byte[] effectiveSalt = (salt != null && salt.length > 0) ? salt : new byte[32];
        byte[] effectiveInfo = info != null ? info : new byte[0];
        byte[] prk = hmacRaw(ikm, effectiveSalt, "HmacSHA3-256");

        byte[] result = new byte[outputLength];
        byte[] t = new byte[0];
        int offset = 0;
        int counter = 1;
        while (offset < outputLength) {
            byte[] blockInput = new byte[t.length + effectiveInfo.length + 1];
            System.arraycopy(t, 0, blockInput, 0, t.length);
            System.arraycopy(effectiveInfo, 0, blockInput, t.length, effectiveInfo.length);
            blockInput[blockInput.length - 1] = (byte) counter++;
            t = hmacRaw(blockInput, prk, "HmacSHA3-256");
            int copyLen = Math.min(t.length, outputLength - offset);
            System.arraycopy(t, 0, result, offset, copyLen);
            offset += copyLen;
        }
        return result;
    }

    static byte[] hmacRaw(byte[] payload, byte[] key, String algorithm) {
        try {
            Mac mac = Mac.getInstance(algorithm);
            mac.init(new SecretKeySpec(key, algorithm));
            return mac.doFinal(payload);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(algorithm + " computation failure", ex);
        }
    }

    public static String generateUuid() {
        return UUID.randomUUID().toString();
    }
}
