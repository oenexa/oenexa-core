package org.oenexa.common.util;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;

/**
 * RFC 6238 / RFC 4226 TOTP generator and verifier using HmacSHA1 with 30-second intervals
 * and 6-digit numeric codes compatible with authenticator apps.
 */
public final class TotpUtils {

    private static final String BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final int SECRET_BYTES = 20;
    private static final int CODE_DIGITS = 6;
    private static final int PERIOD_SECONDS = 30;
    private static final int DEFAULT_WINDOW = 1;
    private static final int[] DIGITS_POWER = {1, 10, 100, 1000, 10000, 100000, 1000000};
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private TotpUtils() {
    }

    /**
     * Generates a cryptographically random 160-bit Base32-encoded TOTP secret.
     */
    public static String generateBase32Secret() {
        byte[] bytes = new byte[SECRET_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return encodeBase32(bytes);
    }

    /**
     * Generates the 6-digit TOTP code for the given Base32 secret at {@code epochSeconds}.
     */
    public static String generateTotp(String base32Secret, long epochSeconds) {
        if (base32Secret == null || base32Secret.isBlank()) {
            throw new IllegalArgumentException("TOTP secret must not be blank");
        }
        if (epochSeconds < 0) {
            throw new IllegalArgumentException("epochSeconds must not be negative");
        }
        byte[] key = decodeBase32(base32Secret);
        long counter = epochSeconds / PERIOD_SECONDS;
        return computeHotp(key, counter);
    }

    /**
     * Verifies a candidate 6-digit TOTP code within the default +/-1 time-step skew window.
     */
    public static boolean verifyTotp(String base32Secret, String code, long epochSeconds) {
        return verifyTotp(base32Secret, code, epochSeconds, DEFAULT_WINDOW);
    }

    /**
     * Verifies a candidate 6-digit TOTP code within {@code +/- windowSteps} using constant-time comparison.
     */
    public static boolean verifyTotp(String base32Secret, String code, long epochSeconds, int windowSteps) {
        if (base32Secret == null || base32Secret.isBlank() || code == null || code.length() != CODE_DIGITS || epochSeconds < 0 || windowSteps < 0) {
            return false;
        }
        for (int i = 0; i < CODE_DIGITS; i++) {
            if (!Character.isDigit(code.charAt(i))) {
                return false;
            }
        }
        byte[] key;
        try {
            key = decodeBase32(base32Secret);
        } catch (IllegalArgumentException ex) {
            return false;
        }
        long currentCounter = epochSeconds / PERIOD_SECONDS;
        byte[] candidateBytes = code.getBytes(StandardCharsets.US_ASCII);
        boolean matched = false;
        for (int offset = -windowSteps; offset <= windowSteps; offset++) {
            long counter = currentCounter + offset;
            if (counter < 0) {
                continue;
            }
            String expected = computeHotp(key, counter);
            if (MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII), candidateBytes)) {
                matched = true;
            }
        }
        return matched;
    }

    private static String computeHotp(byte[] key, long counter) {
        return computeOtp(key, counter, "HmacSHA1");
    }

    static String computeOtp(byte[] key, long counter, String macAlgorithm) {
        try {
            byte[] counterBytes = ByteBuffer.allocate(8).putLong(counter).array();
            Mac mac = Mac.getInstance(macAlgorithm);
            mac.init(new SecretKeySpec(key, macAlgorithm));
            byte[] hash = mac.doFinal(counterBytes);

            int offset = hash[hash.length - 1] & 0x0F;
            int binary = ((hash[offset] & 0x7F) << 24)
                    | ((hash[offset + 1] & 0xFF) << 16)
                    | ((hash[offset + 2] & 0xFF) << 8)
                    | (hash[offset + 3] & 0xFF);
            int otp = binary % DIGITS_POWER[CODE_DIGITS];
            return String.format("%06d", otp);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to compute TOTP digest", ex);
        }
    }

    static String encodeBase32(byte[] data) {
        StringBuilder result = new StringBuilder((data.length * 8 + 4) / 5);
        int buffer = 0;
        int bitsLeft = 0;
        for (byte b : data) {
            buffer = (buffer << 8) | (b & 0xFF);
            bitsLeft += 8;
            while (bitsLeft >= 5) {
                int index = (buffer >> (bitsLeft - 5)) & 0x1F;
                result.append(BASE32_ALPHABET.charAt(index));
                bitsLeft -= 5;
            }
        }
        if (bitsLeft > 0) {
            int index = (buffer << (5 - bitsLeft)) & 0x1F;
            result.append(BASE32_ALPHABET.charAt(index));
        }
        return result.toString();
    }

    static byte[] decodeBase32(String encoded) {
        String normalized = encoded.trim().replace("=", "").replace(" ", "").toUpperCase();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Empty Base32 secret");
        }
        int outputLen = (normalized.length() * 5) / 8;
        byte[] output = new byte[outputLen];
        int buffer = 0;
        int bitsLeft = 0;
        int count = 0;
        for (int i = 0; i < normalized.length(); i++) {
            int val = BASE32_ALPHABET.indexOf(normalized.charAt(i));
            if (val < 0) {
                throw new IllegalArgumentException("Invalid Base32 character: " + normalized.charAt(i));
            }
            buffer = (buffer << 5) | val;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                output[count++] = (byte) ((buffer >> (bitsLeft - 8)) & 0xFF);
                bitsLeft -= 8;
            }
        }
        return output;
    }
}
