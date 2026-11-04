package org.oenexa.common.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuditSignatureUtilsTest {

    @Test
    @DisplayName("Given class instantiation, Then constructor is reachable")
    void testConstructor() {
        AuditSignatureUtils utils = new AuditSignatureUtils();
        assertThat(utils).isNotNull();
    }

    @Test
    @DisplayName("Given a valid payload, When generateSignature is called, Then a valid hex signature is returned")
    void testGenerateSignature_ValidPayload() {
        // Given
        String payload = "audit-event-12345:USER_REGISTERED:tilak";

        // When
        String signature = AuditSignatureUtils.generateSignature(payload);

        // Then
        assertThat(signature).isNotNull().isNotBlank().hasSize(128); // HMAC-SHA512 produces 64 bytes = 128 hex chars
    }

    @Test
    @DisplayName("Given custom secret key, When generateSignature is called, Then signature is verifiable")
    void testVerifySignature_MatchingKey() {
        // Given
        String payload = "compliance-eval-999:APPROVED";
        String customSecret = "custom-super-secure-secret-key-123456789";

        // When
        String signature = AuditSignatureUtils.generateSignature(payload, customSecret);
        boolean isValid = AuditSignatureUtils.verifySignature(payload, signature, customSecret);

        // Then
        assertThat(isValid).isTrue();

        // Null and blank secret key fallback branches
        assertThat(AuditSignatureUtils.generateSignature(payload, null)).isEqualTo(AuditSignatureUtils.generateSignature(payload));
        assertThat(AuditSignatureUtils.generateSignature(payload, "   ")).isEqualTo(AuditSignatureUtils.generateSignature(payload));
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
        String tamperedSignature = "abcdef1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef1234567890abcdef1234567890";

        // When
        boolean isValid = AuditSignatureUtils.verifySignature(payload, tamperedSignature, customSecret);

        // Then
        assertThat(isValid).isFalse();
    }

    @Test
    @DisplayName("Given null payload, When generateSignature is called, Then IllegalArgumentException is thrown")
    void testGenerateSignature_NullPayload() {
        // Given
        String nullPayload = null;

        // When & Then
        assertThatThrownBy(() -> AuditSignatureUtils.generateSignature(nullPayload))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Payload cannot be null");
    }

    @Test
    @DisplayName("Given null arguments, When verifySignature is called, Then it returns false")
    void testVerifySignature_NullArgs() {
        // When & Then
        assertThat(AuditSignatureUtils.verifySignature(null, "sig", "key")).isFalse();
        assertThat(AuditSignatureUtils.verifySignature("payload", null, "key")).isFalse();
    }
}
