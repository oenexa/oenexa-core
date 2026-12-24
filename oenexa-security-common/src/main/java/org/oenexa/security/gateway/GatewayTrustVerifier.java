package org.oenexa.security.gateway;

import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Signs and verifies gateway-forwarded identity assertions using HMAC-SHA256 and a bounded replay window,
 * preventing direct spoofing of X-Oenexa-* headers by untrusted internal callers.
 */
public final class GatewayTrustVerifier {

    public static final String HEADER_GATEWAY_SIGNATURE = "X-Oenexa-Gateway-Signature";
    public static final String HEADER_GATEWAY_TIMESTAMP = "X-Oenexa-Gateway-Timestamp";
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final long DEFAULT_MAX_SKEW_MILLIS = 300_000L;

    private GatewayTrustVerifier() {
    }

    public static String signIdentityHeaders(
            String subjectUuid,
            String userId,
            String roles,
            long timestampMillis,
            String sharedSecret
    ) {
        if (sharedSecret == null || sharedSecret.isBlank()) {
            throw new IllegalArgumentException("Gateway trust shared secret must not be blank");
        }
        String canonical = buildCanonicalPayload(subjectUuid, userId, roles, timestampMillis);
        SecretKey key = new SecretKeySpec(sharedSecret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM);
        return signCanonicalPayload(canonical, key);
    }

    static String signCanonicalPayload(String canonical, SecretKey key) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to sign gateway identity headers", ex);
        }
    }

    public static boolean verifyIdentityHeaders(
            String subjectUuid,
            String userId,
            String roles,
            String timestampHeader,
            String signatureHeader,
            String sharedSecret,
            long nowMillis
    ) {
        if (sharedSecret == null || sharedSecret.isBlank()
                || signatureHeader == null || signatureHeader.isBlank()
                || timestampHeader == null || timestampHeader.isBlank()
                || (isBlank(subjectUuid) && isBlank(userId))) {
            return false;
        }
        long timestampMillis;
        try {
            timestampMillis = Long.parseLong(timestampHeader.trim());
        } catch (NumberFormatException ex) {
            return false;
        }
        if (Math.abs(nowMillis - timestampMillis) > DEFAULT_MAX_SKEW_MILLIS) {
            return false;
        }
        String expected = signIdentityHeaders(subjectUuid, userId, roles, timestampMillis, sharedSecret);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signatureHeader.trim().getBytes(StandardCharsets.UTF_8)
        );
    }

    private static String buildCanonicalPayload(String subjectUuid, String userId, String roles, long timestampMillis) {
        return (subjectUuid == null ? "" : subjectUuid) + "|"
                + (userId == null ? "" : userId) + "|"
                + (roles == null ? "" : roles) + "|"
                + timestampMillis;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
