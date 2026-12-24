package org.oenexa.security.pqc;

import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Dual-Key JWKS Metadata Registry supporting classical {@code RS256} and post-quantum
 * {@code ML-DSA-65} (FIPS 204) versioned signing key descriptors with zero-downtime key rotation.
 */
public final class DualKeyJwksRegistry {

    public enum SigningAlgorithm {
        RS256("RSA", "RS256", "NONE"),
        ML_DSA_65("AKP", "ML-DSA-65", "FIPS-204-ML-DSA-65");

        private final String kty;
        private final String jwaAlg;
        private final String pqcSuite;

        SigningAlgorithm(String kty, String jwaAlg, String pqcSuite) {
            this.kty = kty;
            this.jwaAlg = jwaAlg;
            this.pqcSuite = pqcSuite;
        }

        public String kty() {
            return kty;
        }

        public String jwaAlg() {
            return jwaAlg;
        }

        public String pqcSuite() {
            return pqcSuite;
        }
    }

    public enum KeyStatus {
        ACTIVE, GRACE_VERIFY_ONLY, REVOKED
    }

    public record JwkDescriptor(
            String kid,
            int version,
            SigningAlgorithm algorithm,
            String publicKeyBase64Url,
            KeyStatus status,
            Instant activatedAt,
            Instant expiresAt
    ) {
        public Map<String, Object> toJwkMap() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("kid", kid);
            m.put("kty", algorithm.kty());
            m.put("alg", algorithm.jwaAlg());
            m.put("use", "sig");
            m.put("version", version);
            m.put("pqc_suite", algorithm.pqcSuite());
            m.put("status", status.name());
            m.put("pub", publicKeyBase64Url);
            m.put("activated_at", activatedAt.toString());
            if (expiresAt != null) {
                m.put("expires_at", expiresAt.toString());
            }
            return m;
        }
    }

    private final Map<String, JwkDescriptor> keysByKid = new ConcurrentHashMap<>();

    public JwkDescriptor registerKey(
            String kid,
            int version,
            SigningAlgorithm algorithm,
            byte[] publicKeyBytes,
            Instant expiresAt
    ) {
        if (kid == null || kid.isBlank() || algorithm == null || publicKeyBytes == null || publicKeyBytes.length == 0) {
            throw new IllegalArgumentException("kid, algorithm, and non-empty publicKeyBytes are required");
        }
        if (version <= 0) {
            throw new IllegalArgumentException("version must be positive");
        }
        String encoded = Base64.getUrlEncoder().withoutPadding().encodeToString(publicKeyBytes);
        JwkDescriptor descriptor = new JwkDescriptor(
                kid.trim(), version, algorithm, encoded, KeyStatus.ACTIVE, Instant.now(), expiresAt);
        keysByKid.put(descriptor.kid(), descriptor);
        return descriptor;
    }

    public JwkDescriptor transitionKeyStatus(String kid, KeyStatus newStatus) {
        JwkDescriptor existing = keysByKid.get(kid);
        if (existing == null) {
            throw new IllegalArgumentException("Unknown JWKS kid: " + kid);
        }
        JwkDescriptor updated = new JwkDescriptor(
                existing.kid(), existing.version(), existing.algorithm(),
                existing.publicKeyBase64Url(), newStatus, existing.activatedAt(), existing.expiresAt());
        keysByKid.put(kid, updated);
        return updated;
    }

    public Optional<JwkDescriptor> findVerifiableKey(String kid, Instant now) {
        JwkDescriptor d = keysByKid.get(kid);
        if (d == null || d.status() == KeyStatus.REVOKED) {
            return Optional.empty();
        }
        if (d.expiresAt() != null && now.isAfter(d.expiresAt())) {
            return Optional.empty();
        }
        return Optional.of(d);
    }

    /**
     * Exports all non-revoked, non-expired RS256 and ML-DSA-65 keys in standard JWKS JSON structure.
     */
    public Map<String, Object> exportJwksDocument(Instant now) {
        List<Map<String, Object>> jwkList = keysByKid.values().stream()
                .filter(d -> d.status() != KeyStatus.REVOKED)
                .filter(d -> d.expiresAt() == null || !now.isAfter(d.expiresAt()))
                .map(JwkDescriptor::toJwkMap)
                .toList();
        return Map.of("keys", jwkList);
    }
}
