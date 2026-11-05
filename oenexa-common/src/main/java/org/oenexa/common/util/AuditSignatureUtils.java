package org.oenexa.common.util;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

public final class AuditSignatureUtils {

    private static final String HMAC_SHA512 = "HmacSHA512";
    private static final String DEFAULT_SECRET = "OENEXA_BANKING_GRADE_COMPLIANCE_MASTER_SECRET_2026_ENTERPRISE";

    AuditSignatureUtils() {}

    public static String generateSignature(String payload) {
        return generateSignature(payload, DEFAULT_SECRET);
    }

    public static String generateSignature(String payload, String secretKey) {
        return generateSignature(payload, secretKey, HMAC_SHA512);
    }

    static String generateSignature(String payload, String secretKey, String algorithm) {
        if (payload == null) {
            throw new IllegalArgumentException("Payload cannot be null");
        }
        String key = (secretKey == null || secretKey.isBlank()) ? DEFAULT_SECRET : secretKey;
        try {
            Mac mac = Mac.getInstance(algorithm);
            SecretKeySpec secretKeySpec = new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), algorithm);
            mac.init(secretKeySpec);
            byte[] hmacBytes = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hmacBytes);
        } catch (Exception e) {
            throw new IllegalStateException("Crypto digest failure", e);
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
