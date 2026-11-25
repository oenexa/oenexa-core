package org.oenexa.compliance.service.fake;

/**
 * Ensures unit tests running outside Spring Boot have a deterministic non-production HMAC secret.
 */
public final class ComplianceTestSecretHelper {

    public static final String TEST_SECRET = "test-compliance-audit-hmac-secret-not-for-prod";

    private ComplianceTestSecretHelper() {
    }

    public static void ensureTestSecret() {
        String existing = System.getProperty("oenexa.audit.hmac-secret");
        if (existing == null || existing.isBlank()) {
            System.setProperty("oenexa.audit.hmac-secret", TEST_SECRET);
        }
    }
}
