package org.oenexa.securitysvc.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.securitysvc.dto.*;
import org.oenexa.securitysvc.entity.SecretKeyEntity;
import org.oenexa.securitysvc.entity.SecretStatus;
import org.oenexa.securitysvc.repository.fake.InMemoryHmacNonceRepository;
import org.oenexa.securitysvc.repository.fake.InMemorySecretKeyRepository;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("SecurityVaultServiceImpl BDD Test Suite")
class SecurityVaultServiceImplTest {

    private InMemorySecretKeyRepository secretKeyRepository;
    private InMemoryHmacNonceRepository hmacNonceRepository;
    private SecurityVaultServiceImpl service;

    @BeforeEach
    void setUp() {
        secretKeyRepository = new InMemorySecretKeyRepository();
        hmacNonceRepository = new InMemoryHmacNonceRepository();
        service = new SecurityVaultServiceImpl(secretKeyRepository, hmacNonceRepository, "test-vault-master-key-2026");
    }

    @Test
    @DisplayName("Given null or blank request, When rotateSecret is called, Then throw IllegalArgumentException")
    void testRotateSecretNullOrBlank() {
        assertThrows(IllegalArgumentException.class, () -> service.rotateSecret(null));
        assertThrows(IllegalArgumentException.class, () -> service.rotateSecret(RotateSecretRequest.builder().keyName("").build()));
        assertThrows(IllegalArgumentException.class, () -> service.rotateSecret(RotateSecretRequest.builder().keyName("   ").build()));
    }

    @Test
    @DisplayName("Given valid rotation request, When rotateSecret called twice, Then encrypt at rest, mask reads, and deprecate prior version")
    void testRotateSecretSuccessAndMasking() {
        // Given
        RotateSecretRequest req1 = RotateSecretRequest.builder()
                .keyName("TRADING_API_KEY")
                .algorithm("HmacSHA256")
                .validityDays(60)
                .build();

        // When
        SecretKeyResponse resp1 = service.rotateSecret(req1);
        SecretKeyResponse resp2 = service.rotateSecret(RotateSecretRequest.builder().keyName("TRADING_API_KEY").build());

        // Then
        assertEquals(1, resp1.getKeyVersion());
        assertEquals(2, resp2.getKeyVersion());
        assertNotEquals("********", resp2.getSecretValue());

        List<SecretKeyEntity> history = secretKeyRepository.findByKeyNameOrderByKeyVersionDesc("TRADING_API_KEY");
        assertEquals(2, history.size());
        assertEquals(SecretStatus.ACTIVE, history.getFirst().getStatus());
        assertTrue(history.getFirst().getSecretCiphertext().startsWith("v1:"));
        assertEquals(SecretStatus.DEPRECATED, history.get(1).getStatus());

        SecretKeyResponse active = service.getActiveSecret("TRADING_API_KEY");
        assertNotNull(active);
        assertEquals("********", active.getSecretValue());
        assertEquals(2, service.getSecretHistory("TRADING_API_KEY").size());
    }

    @Test
    @DisplayName("Given unconfigured blank vault master key, When rotateSecret or decrypt invoked, Then fail closed")
    void testBlankMasterKeyFailsClosed() {
        // Given
        SecurityVaultServiceImpl unconfigured = new SecurityVaultServiceImpl(
                secretKeyRepository, hmacNonceRepository, "   ");
        service.rotateSecret(RotateSecretRequest.builder().keyName("ENCRYPTED_KEY").build());
        long now = System.currentTimeMillis();

        // When & Then
        assertThrows(IllegalStateException.class,
                () -> unconfigured.rotateSecret(RotateSecretRequest.builder().keyName("K_FAIL").build()));
        assertThrows(IllegalStateException.class,
                () -> unconfigured.validateHmac(ValidateHmacRequest.builder()
                        .clientId("C1").keyName("ENCRYPTED_KEY").payload("p").signature("s").nonce("n1").timestamp(now).build()));
    }

    @Test
    @DisplayName("Given null or blank keyName, When getActiveSecret or getSecretHistory called, Then throw IllegalArgumentException")
    void testGetActiveAndHistoryNullOrBlank() {
        assertThrows(IllegalArgumentException.class, () -> service.getActiveSecret(null));
        assertThrows(IllegalArgumentException.class, () -> service.getActiveSecret("   "));
        assertThrows(IllegalArgumentException.class, () -> service.getSecretHistory(null));
        assertThrows(IllegalArgumentException.class, () -> service.getSecretHistory("   "));

        assertNull(service.getActiveSecret("NON_EXISTENT_KEY"));
        assertTrue(service.getSecretHistory("NON_EXISTENT_KEY").isEmpty());
    }

    @Test
    @DisplayName("Given timestamp skewed beyond 5 minutes, When validateHmac is called, Then reject with TIMESTAMP_OUT_OF_BOUNDS")
    void testValidateHmacTimestampOutOfBounds() {
        long oldTimestamp = System.currentTimeMillis() - 400_000L;
        ValidateHmacRequest req = ValidateHmacRequest.builder()
                .clientId("CLIENT_1").keyName("KEY_1").payload("data").signature("sig").nonce("n").timestamp(oldTimestamp).build();

        ValidateHmacResponse resp = service.validateHmac(req);
        assertFalse(resp.isValid());
        assertEquals("TIMESTAMP_OUT_OF_BOUNDS", resp.getReason());
    }

    @Test
    @DisplayName("Given valid key and nonce, When validateHmac called twice, Then accept first and reject replay")
    void testValidateHmacReplayNonce() {
        // Given
        SecretKeyResponse rotated = service.rotateSecret(
                RotateSecretRequest.builder().keyName("KEY_1").algorithm("HmacSHA256").build());
        long now = System.currentTimeMillis();
        String nonce = "replay-nonce-999";
        String validSig = service.computeHmac(rotated.getSecretValue(), "transfer:100:USD:" + nonce + ":" + now, "HmacSHA256");
        ValidateHmacRequest req = ValidateHmacRequest.builder()
                .clientId("CLIENT_1").keyName("KEY_1").payload("transfer:100:USD")
                .signature(validSig).nonce(nonce).timestamp(now).build();

        // When
        ValidateHmacResponse resp1 = service.validateHmac(req);
        ValidateHmacResponse resp2 = service.validateHmac(req);

        // Then
        assertTrue(resp1.isValid());
        assertEquals("VALID", resp1.getReason());
        assertTrue(hmacNonceRepository.existsByNonce(nonce));
        assertFalse(resp2.isValid());
        assertEquals("NONCE_ALREADY_USED", resp2.getReason());
    }

    @Test
    @DisplayName("Given unknown key or bad signature, When validateHmac called, Then reject appropriately")
    void testValidateHmacKeyNotFoundAndBadSig() {
        long now = System.currentTimeMillis();
        ValidateHmacResponse notFound = service.validateHmac(ValidateHmacRequest.builder()
                .clientId("C1").keyName("UNKNOWN_KEY").payload("d").signature("s").nonce("nf-1").timestamp(now).build());
        assertFalse(notFound.isValid());
        assertEquals("KEY_NOT_FOUND", notFound.getReason());

        service.rotateSecret(RotateSecretRequest.builder().keyName("KEY_2").algorithm("HmacSHA256").build());
        ValidateHmacResponse badSig = service.validateHmac(ValidateHmacRequest.builder()
                .clientId("C1").keyName("KEY_2").payload("d").signature("00".repeat(32)).nonce("nf-2").timestamp(now).build());
        assertFalse(badSig.isValid());
        assertEquals("SIGNATURE_MISMATCH", badSig.getReason());
        assertThrows(IllegalArgumentException.class, () -> service.validateHmac(null));
    }

    @Test
    @DisplayName("Given authorize requests, When key missing, signature invalid, or signature valid, Then fail closed or authorize")
    void testAuthorizeFlows() {
        // Missing key fails closed with KEY_NOT_FOUND (no hardcoded fallback secret!)
        CryptoAuthorizationResponse missingKey = service.authorize(AuthorizeRequest.builder()
                .clientId("MISSING_CLIENT").action("READ").resource("ACCOUNT").tokenSignature("any").build());
        assertFalse(missingKey.isAuthorized());
        assertEquals("KEY_NOT_FOUND", missingKey.getStatusReason());

        // Rotated key authorizes matching signature and rejects invalid signature
        SecretKeyResponse rotated = service.rotateSecret(
                RotateSecretRequest.builder().keyName("CLIENT_INSTITUTION_A").algorithm("HmacSHA256").build());
        String sig = service.computeHmac(rotated.getSecretValue(), "CLIENT_INSTITUTION_A:EXECUTE_ORDER:BTC_USDT", "HmacSHA256");

        CryptoAuthorizationResponse ok = service.authorize(AuthorizeRequest.builder()
                .clientId("CLIENT_INSTITUTION_A").action("EXECUTE_ORDER").resource("BTC_USDT").tokenSignature(sig).build());
        assertTrue(ok.isAuthorized());
        assertEquals("AUTHORIZED", ok.getStatusReason());

        CryptoAuthorizationResponse bad = service.authorize(AuthorizeRequest.builder()
                .clientId("CLIENT_INSTITUTION_A").action("EXECUTE_ORDER").resource("BTC_USDT").tokenSignature("bad").build());
        assertFalse(bad.isAuthorized());
        assertEquals("UNAUTHORIZED_SIGNATURE", bad.getStatusReason());

        // Falls back to AUTH_MASTER_KEY if configured in DB
        SecretKeyResponse master = service.rotateSecret(
                RotateSecretRequest.builder().keyName("AUTH_MASTER_KEY").build());
        String mSig = service.computeHmac(master.getSecretValue(), "CLIENT_DEFAULT:READ:BALANCE", "HmacSHA256");
        CryptoAuthorizationResponse masterOk = service.authorize(AuthorizeRequest.builder()
                .clientId("CLIENT_DEFAULT").action("READ").resource("BALANCE").tokenSignature(mSig).build());
        assertTrue(masterOk.isAuthorized());

        assertThrows(IllegalArgumentException.class, () -> service.authorize(null));
        assertThrows(IllegalArgumentException.class, () -> service.authorize(AuthorizeRequest.builder().build()));
        assertThrows(IllegalArgumentException.class, () -> service.authorize(AuthorizeRequest.builder().clientId("C").build()));
        assertThrows(IllegalArgumentException.class, () -> service.authorize(AuthorizeRequest.builder().clientId("C").action("A").build()));
    }

    @Test
    @DisplayName("Given computeHmac inputs, When called with valid or invalid algorithm/nulls, Then compute or throw")
    void testComputeHmac() {
        String h256 = service.computeHmac("secretKey123", "hello", "HmacSHA256");
        String h512 = service.computeHmac("secretKey123", "hello", "HmacSHA512");
        assertNotEquals(h256, h512);
        assertEquals(h256, service.computeHmac("secretKey123", "hello", null));
        assertThrows(IllegalArgumentException.class, () -> service.computeHmac(null, "hello", "HmacSHA256"));
        assertThrows(IllegalArgumentException.class, () -> service.computeHmac("key", null, "HmacSHA256"));
        assertThrows(IllegalStateException.class, () -> service.computeHmac("key", "hello", "INVALID_ALGO_XYZ"));
    }
}
