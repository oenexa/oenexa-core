package org.oenexa.common.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("AesEncryptionUtils AES-256-GCM BDD Test Suite")
class AesEncryptionUtilsTest {

    private static final String MASTER_SECRET = "oenexa-enterprise-vault-master-key-test-only";

    @Test
    @DisplayName("Given plaintext and master secret, When encrypted twice, Then unique IV ciphertexts decrypt to original plaintext")
    void testEncryptAndDecrypt_RoundTrip() {
        // Given
        String apiKey = "exch_live_991823847_secret_credential";

        // When
        String encrypted1 = AesEncryptionUtils.encrypt(apiKey, MASTER_SECRET);
        String encrypted2 = AesEncryptionUtils.encrypt(apiKey, MASTER_SECRET);
        String decrypted = AesEncryptionUtils.decrypt(encrypted1, MASTER_SECRET);

        // Then
        assertThat(encrypted1).startsWith("v1:").isNotEqualTo(encrypted2);
        assertThat(decrypted).isEqualTo(apiKey);
    }

    @Test
    @DisplayName("Given tampered ciphertext or wrong key, When decrypted, Then fails authentication tag verification")
    void testDecrypt_TamperedOrWrongKey() {
        // Given
        String encrypted = AesEncryptionUtils.encrypt("sensitive-value", MASTER_SECRET);
        char lastChar = encrypted.charAt(encrypted.length() - 2);
        String tampered = encrypted.substring(0, encrypted.length() - 2) + (lastChar == 'A' ? 'B' : 'A') + "=";

        // When & Then
        assertThatThrownBy(() -> AesEncryptionUtils.decrypt(encrypted, "wrong-master-secret"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> AesEncryptionUtils.decrypt(tampered, MASTER_SECRET))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("Given invalid arguments, When encrypt or decrypt called, Then IllegalArgumentException is thrown")
    void testInvalidInputs() {
        // Given & When & Then
        assertThatThrownBy(() -> AesEncryptionUtils.deriveKey256(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AesEncryptionUtils.deriveKey256("   ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AesEncryptionUtils.encrypt(null, MASTER_SECRET)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AesEncryptionUtils.decrypt(null, MASTER_SECRET)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AesEncryptionUtils.decrypt("legacy-raw-payload", MASTER_SECRET))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AesEncryptionUtils.decrypt("v1:AAAA", MASTER_SECRET))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
