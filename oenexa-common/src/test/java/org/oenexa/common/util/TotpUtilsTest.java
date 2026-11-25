package org.oenexa.common.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("TotpUtils RFC 6238 BDD Test Suite")
class TotpUtilsTest {

    // RFC 6238 Section B ASCII "12345678901234567890" encoded in Base32
    private static final String RFC6238_BASE32_SECRET = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    @Test
    @DisplayName("Given random secret generation, When generateBase32Secret is called, Then valid 32-char Base32 secrets are produced")
    void testGenerateBase32Secret() {
        // Given & When
        String secret1 = TotpUtils.generateBase32Secret();
        String secret2 = TotpUtils.generateBase32Secret();

        // Then
        assertThat(secret1).hasSize(32).matches("^[A-Z2-7]+$");
        assertThat(secret2).hasSize(32).isNotEqualTo(secret1);
    }

    @Test
    @DisplayName("Given RFC 6238 SHA1 test vector, When generateTotp is called at known epoch, Then exact expected TOTP code matches")
    void testGenerateTotp_Rfc6238Vector() {
        // Given & When & Then (RFC 6238 t=59 => 94287082 mod 10^6 = 287082)
        assertThat(TotpUtils.generateTotp(RFC6238_BASE32_SECRET, 59L)).isEqualTo("287082");
        assertThat(TotpUtils.generateTotp(RFC6238_BASE32_SECRET, 1111111109L)).isEqualTo("081804");
    }

    @Test
    @DisplayName("Given generated TOTP secret, When verifyTotp checks exact, skewed, expired, and malformed inputs, Then enforces window strictly")
    void testVerifyTotp_WindowAndInvalidInputs() {
        // Given
        String secret = TotpUtils.generateBase32Secret();
        long epoch = 1_700_000_000L;
        String currentCode = TotpUtils.generateTotp(secret, epoch);
        String prevStepCode = TotpUtils.generateTotp(secret, epoch - 30L);
        String oldStepCode = TotpUtils.generateTotp(secret, epoch - 120L);

        // When & Then
        assertThat(TotpUtils.verifyTotp(secret, currentCode, epoch)).isTrue();
        assertThat(TotpUtils.verifyTotp(secret, prevStepCode, epoch)).isTrue();
        assertThat(TotpUtils.verifyTotp(secret, oldStepCode, epoch)).isFalse();
        assertThat(TotpUtils.verifyTotp(secret, "000000", 10L, 2)).isEqualTo(
                TotpUtils.verifyTotp(secret, TotpUtils.generateTotp(secret, 10L), 10L, 2)
                        && "000000".equals(TotpUtils.generateTotp(secret, 10L)));

        // Malformed inputs fail closed
        assertThat(TotpUtils.verifyTotp(null, currentCode, epoch)).isFalse();
        assertThat(TotpUtils.verifyTotp("   ", currentCode, epoch)).isFalse();
        assertThat(TotpUtils.verifyTotp(secret, null, epoch)).isFalse();
        assertThat(TotpUtils.verifyTotp(secret, "12345", epoch)).isFalse();
        assertThat(TotpUtils.verifyTotp(secret, "12A456", epoch)).isFalse();
        assertThat(TotpUtils.verifyTotp(secret, currentCode, -1L)).isFalse();
        assertThat(TotpUtils.verifyTotp(secret, currentCode, epoch, -1)).isFalse();
        assertThat(TotpUtils.verifyTotp("INVALID!19", currentCode, epoch)).isFalse();
    }

    @Test
    @DisplayName("Given invalid Base32 inputs or negative epoch, When generateTotp or decodeBase32 called, Then throws IllegalArgumentException")
    void testInvalidInputs() {
        // Given & When & Then
        assertThatThrownBy(() -> TotpUtils.generateTotp(null, 59L)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TotpUtils.generateTotp("  ", 59L)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TotpUtils.generateTotp(RFC6238_BASE32_SECRET, -5L)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TotpUtils.decodeBase32("===")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TotpUtils.decodeBase32("INVALID!KEY")).isInstanceOf(IllegalArgumentException.class);

        // Non-multiple-of-5 byte length Base32 padding branch (3 bytes = 24 bits -> 5 chars)
        byte[] sample = new byte[]{0x12, 0x34, 0x56};
        String encoded = TotpUtils.encodeBase32(sample);
        assertThat(TotpUtils.decodeBase32(encoded + "===")).isEqualTo(sample);
    }
}
