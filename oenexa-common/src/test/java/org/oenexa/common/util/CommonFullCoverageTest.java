package org.oenexa.common.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.catalog.CoinCatalog;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("oenexa-common: Full Fail-Closed Exception & Catalog Edge Coverage")
class CommonFullCoverageTest {

    @Test
    @DisplayName("Given invalid JCA algorithm names, when invoking crypto/AES/TOTP helpers, then IllegalStateException is thrown fail-closed")
    void givenInvalidAlgorithms_whenInvokingCryptoHelpers_thenThrowsIllegalStateException() {
        assertThrows(IllegalStateException.class,
                () -> CryptoUtils.hmac("payload", "secret", "NO_SUCH_MAC"));
        assertThrows(IllegalStateException.class,
                () -> AesEncryptionUtils.deriveKey256("secret", "NO_SUCH_DIGEST"));
        assertThrows(IllegalStateException.class,
                () -> AesEncryptionUtils.encrypt("hello", "secret", "NO/SUCH/CIPHER"));
        assertThrows(IllegalStateException.class,
                () -> TotpUtils.computeOtp(new byte[]{1, 2, 3}, 1L, "NO_SUCH_MAC"));
    }

    @Test
    @DisplayName("Given env fallback or missing secret in AuditSignatureUtils, when resolving secret, then returns env or throws fail-closed")
    void givenEnvSecretOrMissing_whenResolvingAuditSecret_thenBehavesFailClosed() {
        assertEquals("env-secret", AuditSignatureUtils.resolveConfiguredSecret(null, "env-secret"));
        assertEquals("env-secret", AuditSignatureUtils.resolveConfiguredSecret("  ", "env-secret"));
        assertThrows(IllegalStateException.class,
                () -> AuditSignatureUtils.resolveConfiguredSecret(null, null));
        assertThrows(IllegalStateException.class,
                () -> AuditSignatureUtils.resolveConfiguredSecret("", "  "));
    }

    @Test
    @DisplayName("Given CoinCatalog, when querying confirmations, network fees, and default pairs, then non-empty metadata is returned")
    void givenCoinCatalog_whenQueryingMetadata_thenReturnsValidCollections() {
        assertFalse(CoinCatalog.networkConfirmationsMap().isEmpty());
        assertFalse(CoinCatalog.networkFees().isEmpty());
        assertFalse(CoinCatalog.defaultPairSymbols().isEmpty());
    }
}
