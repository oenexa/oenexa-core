package org.oenexa.common.util;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class AuditSignatureUtils {

    private static final String HMAC_SHA512 = "HmacSHA512";
    private static final String DEFAULT_SECRET = "OENEXA_BANKING_GRADE_COMPLIANCE_MASTER_SECRET_2026_ENTERPRISE";

    private AuditSignatureUtils() {}

    public static String generateSignature(String payload) {
        return generateSignature(payload, DEFAULT_SECRET);
    }

    public static String generateSignature(String payload, String secretKey) {
        if (payload == null) {
            throw new IllegalArgumentException("Payload cannot be null");
        }
        String key = (secretKey == null || secretKey.isBlank()) ? DEFAULT_SECRET : secretKey;
        try {
            Mac mac = Mac.getInstance(HMAC_SHA512);
            SecretKeySpec secretKeySpec = new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), HMAC_SHA512);
            mac.init(secretKeySpec);
            byte[] hmacBytes = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hmacBytes);
        } catch (Exception e) {
            // Fallback to SHA-256 digest
            try {
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                byte[] hash = digest.digest((payload + key).getBytes(StandardCharsets.UTF_8));
                return HexFormat.of().formatHex(hash);
            } catch (NoSuchAlgorithmException ex) {
                throw new IllegalStateException("Crypto digest failure", ex);
            }
        }
    }

    public static boolean verifySignature(String payload, String signature, String secretKey) {
        if (payload == null || signature == null) {
            return false;
        }
        String expected = generateSignature(payload, secretKey);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8)
        );
    }
}
