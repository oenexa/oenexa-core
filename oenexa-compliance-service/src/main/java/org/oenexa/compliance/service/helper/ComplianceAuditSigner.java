package org.oenexa.compliance.service.helper;

import org.oenexa.common.util.AuditSignatureUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

/**
 * Centralized fail-closed HMAC signature utility for compliance domain services.
 * Never embeds hardcoded secrets or insecure {@code hashCode()} fallbacks.
 */
@Component
public class ComplianceAuditSigner {

    private final String configuredSecret;

    public ComplianceAuditSigner() {
        this("");
    }

    @Autowired
    public ComplianceAuditSigner(@Value("${oenexa.audit.hmac-secret:}") String configuredSecret) {
        this.configuredSecret = configuredSecret;
    }

    public String sign(String payload) {
        return sign(payload, "HmacSHA256");
    }

    public String sign(String payload, String algorithm) {
        if (payload == null) {
            throw new IllegalArgumentException("Payload cannot be null for compliance audit signature");
        }
        String algo = (algorithm != null && !algorithm.isBlank()) ? algorithm.trim() : "HmacSHA256";
        String secret = (configuredSecret != null && !configuredSecret.isBlank())
                ? configuredSecret
                : AuditSignatureUtils.resolveConfiguredSecret();
        try {
            Mac mac = Mac.getInstance(algo);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), algo));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Compliance HMAC signing failed for algorithm: " + algo, ex);
        }
    }
}
