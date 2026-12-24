package org.oenexa.common.util;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Tamper-evident HMAC-SHA512 signature utility for audit and compliance logs.
 * Fails closed when no explicit secret is supplied and {@code oenexa.audit.hmac-secret} /
 * {@code OENEXA_AUDIT_HMAC_SECRET} is unconfigured.
 */
public final class AuditSignatureUtils {

    public static final String SECRET_PROPERTY = "oenexa.audit.hmac-secret";
    public static final String SECRET_ENV = "OENEXA_AUDIT_HMAC_SECRET";
    private static final String HMAC_SHA512 = "HmacSHA512";

    AuditSignatureUtils() {
    }

    public static String resolveConfiguredSecret() {
        return resolveConfiguredSecret(System.getProperty(SECRET_PROPERTY), System.getenv(SECRET_ENV));
    }

    static String resolveConfiguredSecret(String prop, String env) {
        if (prop != null && !prop.isBlank()) {
            return prop;
        }
        if (env != null && !env.isBlank()) {
            return env;
        }
        throw new IllegalStateException(
                "Audit HMAC signing secret is not configured; set system property '"
                        + SECRET_PROPERTY + "' or environment variable '" + SECRET_ENV + "'");
    }

    public static String generateSignature(String payload) {
        return generateSignature(payload, resolveConfiguredSecret());
    }

    public static String generateSignature(String payload, String secretKey) {
        return generateSignature(payload, secretKey, HMAC_SHA512);
    }

    static String generateSignature(String payload, String secretKey, String algorithm) {
        if (payload == null) {
            throw new IllegalArgumentException("Payload cannot be null for signature generation");
        }
        String key = (secretKey == null || secretKey.isBlank()) ? resolveConfiguredSecret() : secretKey;
        try {
            Mac mac = Mac.getInstance(algorithm);
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), algorithm));
            byte[] rawHmac = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(rawHmac);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Crypto digest failure during HMAC audit signature computation", ex);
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
