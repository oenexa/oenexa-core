package org.oenexa.common.util;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("AuditSignatureUtils BDD Test Suite")
class AuditSignatureUtilsTest {

    private static final String TEST_SECRET = "test-oenexa-audit-hmac-key-2026-not-for-prod";

    @AfterEach
    void tearDown() {
        System.clearProperty(AuditSignatureUtils.SECRET_PROPERTY);
    }

    @Test
    @DisplayName("Given class instantiation, Then constructor is reachable")
    void testConstructor() {
        AuditSignatureUtils utils = new AuditSignatureUtils();
        assertThat(utils).isNotNull();
    }

    @Test
    @DisplayName("Given configured audit secret property and valid payload, When generateSignature is called, Then 128-char hex HMAC-SHA512 is returned")
    void testGenerateSignature_ValidPayload() {
        // Given
        System.setProperty(AuditSignatureUtils.SECRET_PROPERTY, TEST_SECRET);
        String payload = "audit-event-12345:USER_REGISTERED:tilak";

        // When
        String signature = AuditSignatureUtils.generateSignature(payload);

        // Then
        assertThat(signature).isNotNull().isNotBlank().hasSize(128);
        assertThat(AuditSignatureUtils.generateSignature(payload, null)).isEqualTo(signature);
        assertThat(AuditSignatureUtils.generateSignature(payload, "   ")).isEqualTo(signature);
    }

    @Test
    @DisplayName("Given unconfigured secret property or env, When generateSignature without explicit key is called, Then fails closed")
    void testGenerateSignature_FailsClosedWhenUnconfigured() {
        // Given
        System.setProperty(AuditSignatureUtils.SECRET_PROPERTY, "  ");

        // When & Then
        if (System.getenv(AuditSignatureUtils.SECRET_ENV) == null) {
            assertThatThrownBy(() -> AuditSignatureUtils.generateSignature("payload"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining(AuditSignatureUtils.SECRET_ENV);
        }
    }

    @Test
    @DisplayName("Given custom secret key, When generateSignature and verifySignature are called, Then signature validates cleanly")
    void testVerifySignature_MatchingKey() {
        // Given
        String payload = "compliance-eval-999:APPROVED";
        String customSecret = "custom-super-secure-secret-key-123456789";

        // When
        String signature = AuditSignatureUtils.generateSignature(payload, customSecret);
        boolean isValid = AuditSignatureUtils.verifySignature(payload, signature, customSecret);

        // Then
        assertThat(isValid).isTrue();
    }

    @Test
    @DisplayName("Given invalid algorithm, When generateSignature is called, Then IllegalStateException is thrown")
    void testGenerateSignature_InvalidAlgorithm() {
        assertThatThrownBy(() -> AuditSignatureUtils.generateSignature("payload", "secret", "INVALID_ALGORITHM"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Crypto digest failure");
    }

    @Test
    @DisplayName("Given tampered signature, When verifySignature is called, Then it returns false")
    void testVerifySignature_TamperedSignature() {
        // Given
        String payload = "compliance-eval-999:APPROVED";
        String customSecret = "secret";
        String tamperedSignature = "abcdef1234567890".repeat(8);

        // When
        boolean isValid = AuditSignatureUtils.verifySignature(payload, tamperedSignature, customSecret);

        // Then
        assertThat(isValid).isFalse();
    }

    @Test
    @DisplayName("Given null payload or arguments, When generateSignature or verifySignature is called, Then fails safely")
    void testNullArguments() {
        assertThatThrownBy(() -> AuditSignatureUtils.generateSignature(null, "explicit-secret"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Payload cannot be null");
        assertThat(AuditSignatureUtils.verifySignature(null, "sig", "key")).isFalse();
        assertThat(AuditSignatureUtils.verifySignature("payload", null, "key")).isFalse();
    }
}
