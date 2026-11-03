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

class SecurityVaultServiceImplTest {

    private InMemorySecretKeyRepository secretKeyRepository;
    private InMemoryHmacNonceRepository hmacNonceRepository;
    private SecurityVaultServiceImpl service;

    @BeforeEach
    void setUp() {
        secretKeyRepository = new InMemorySecretKeyRepository();
        hmacNonceRepository = new InMemoryHmacNonceRepository();
        service = new SecurityVaultServiceImpl(secretKeyRepository, hmacNonceRepository);
    }

    @Test
    @DisplayName("Given null or blank request, When rotateSecret is called, Then throw IllegalArgumentException")
    void testRotateSecretNullOrBlank() {
        assertThrows(IllegalArgumentException.class, () -> service.rotateSecret(null));
        assertThrows(IllegalArgumentException.class, () -> service.rotateSecret(RotateSecretRequest.builder().keyName("").build()));
        assertThrows(IllegalArgumentException.class, () -> service.rotateSecret(RotateSecretRequest.builder().keyName("   ").build()));
    }

    @Test
    @DisplayName("Given default service with null repositories, When rotateSecret is called, Then return generated response")
    void testRotateSecretDefaultConstructor() {
        SecurityVaultServiceImpl defaultService = new SecurityVaultServiceImpl();
        RotateSecretRequest req = RotateSecretRequest.builder()
                .keyName("DEFAULT_KEY")
                .algorithm("HmacSHA256")
                .validityDays(30)
                .build();

        SecretKeyResponse resp = defaultService.rotateSecret(req);
        assertNotNull(resp);
        assertEquals("DEFAULT_KEY", resp.getKeyName());
        assertEquals(1, resp.getKeyVersion());
        assertEquals(SecretStatus.ACTIVE, resp.getStatus());
        assertNotNull(resp.getSecretValue());

        assertNull(defaultService.getActiveSecret("DEFAULT_KEY"));
        assertTrue(defaultService.getSecretHistory("DEFAULT_KEY").isEmpty());

        ValidateHmacResponse vResp = defaultService.validateHmac(ValidateHmacRequest.builder()
                .clientId("C1")
                .keyName("DEFAULT_KEY")
                .payload("test")
                .signature("sig")
                .nonce("nonce-default")
                .timestamp(System.currentTimeMillis())
                .build());
        assertFalse(vResp.isValid());
        assertEquals("VAULT_UNAVAILABLE", vResp.getReason());
    }

    @Test
    @DisplayName("Given valid rotation request, When rotateSecret is called first time and second time, Then deprecate old and increment version")
    void testRotateSecretSuccessAndDeprecation() {
        RotateSecretRequest req1 = RotateSecretRequest.builder()
                .keyName("TRADING_API_KEY")
                .algorithm("HmacSHA256")
                .validityDays(60)
                .build();

        SecretKeyResponse resp1 = service.rotateSecret(req1);
        assertNotNull(resp1);
        assertEquals(1, resp1.getKeyVersion());
        assertEquals(SecretStatus.ACTIVE, resp1.getStatus());

        // Rotate again with default algorithm and days
        RotateSecretRequest req2 = RotateSecretRequest.builder()
                .keyName("TRADING_API_KEY")
                .build();

        SecretKeyResponse resp2 = service.rotateSecret(req2);
        assertNotNull(resp2);
        assertEquals(2, resp2.getKeyVersion());
        assertEquals(SecretStatus.ACTIVE, resp2.getStatus());

        // Verify old key is deprecated
        List<SecretKeyEntity> history = secretKeyRepository.findByKeyNameOrderByKeyVersionDesc("TRADING_API_KEY");
        assertEquals(2, history.size());
        assertEquals(SecretStatus.ACTIVE, history.get(0).getStatus());
        assertEquals(SecretStatus.DEPRECATED, history.get(1).getStatus());

        // Get Active Secret
        SecretKeyResponse active = service.getActiveSecret("TRADING_API_KEY");
        assertNotNull(active);
        assertEquals(2, active.getKeyVersion());

        // Get History
        List<SecretKeyResponse> historyResponses = service.getSecretHistory("TRADING_API_KEY");
        assertEquals(2, historyResponses.size());
        assertEquals(2, historyResponses.get(0).getKeyVersion());
    }

    @Test
    @DisplayName("Given null or blank keyName, When getActiveSecret or getSecretHistory is called, Then throw IllegalArgumentException")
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
                .clientId("CLIENT_1")
                .keyName("KEY_1")
                .payload("data")
                .signature("any_sig")
                .nonce("nonce-101")
                .timestamp(oldTimestamp)
                .build();

        ValidateHmacResponse resp = service.validateHmac(req);
        assertFalse(resp.isValid());
        assertEquals("TIMESTAMP_OUT_OF_BOUNDS", resp.getReason());
    }

    @Test
    @DisplayName("Given replayed nonce, When validateHmac is called second time, Then reject with NONCE_ALREADY_USED")
    void testValidateHmacReplayNonce() {
        // Pre-rotate key
        service.rotateSecret(RotateSecretRequest.builder().keyName("KEY_1").algorithm("HmacSHA256").build());
        SecretKeyResponse activeKey = service.getActiveSecret("KEY_1");

        long now = System.currentTimeMillis();
        String nonce = "replay-nonce-999";
        String message = "transfer:100:USD:" + nonce + ":" + now;
        String validSig = service.computeHmac(activeKey.getSecretValue(), message, "HmacSHA256");

        ValidateHmacRequest req = ValidateHmacRequest.builder()
                .clientId("CLIENT_1")
                .keyName("KEY_1")
                .payload("transfer:100:USD")
                .signature(validSig)
                .nonce(nonce)
                .timestamp(now)
                .build();

        // First call - should succeed
        ValidateHmacResponse resp1 = service.validateHmac(req);
        assertTrue(resp1.isValid());
        assertEquals("VALID", resp1.getReason());
        assertTrue(hmacNonceRepository.existsByNonce(nonce));

        // Second call with same nonce - should fail as replay
        ValidateHmacResponse resp2 = service.validateHmac(req);
        assertFalse(resp2.isValid());
        assertEquals("NONCE_ALREADY_USED", resp2.getReason());
    }

    @Test
    @DisplayName("Given non-existent key, When validateHmac is called, Then reject with KEY_NOT_FOUND")
    void testValidateHmacKeyNotFound() {
        ValidateHmacRequest req = ValidateHmacRequest.builder()
                .clientId("CLIENT_1")
                .keyName("UNKNOWN_KEY")
                .payload("data")
                .signature("sig")
                .nonce("nonce-fresh")
                .timestamp(System.currentTimeMillis())
                .build();

        ValidateHmacResponse resp = service.validateHmac(req);
        assertFalse(resp.isValid());
        assertEquals("KEY_NOT_FOUND", resp.getReason());
    }

    @Test
    @DisplayName("Given invalid signature, When validateHmac is called, Then reject with SIGNATURE_MISMATCH")
    void testValidateHmacSignatureMismatch() {
        service.rotateSecret(RotateSecretRequest.builder().keyName("KEY_2").algorithm("HmacSHA256").build());

        ValidateHmacRequest req = ValidateHmacRequest.builder()
                .clientId("CLIENT_1")
                .keyName("KEY_2")
                .payload("data")
                .signature("0000000000000000000000000000000000000000000000000000000000000000")
                .nonce("nonce-fresh-2")
                .timestamp(System.currentTimeMillis())
                .build();

        ValidateHmacResponse resp = service.validateHmac(req);
        assertFalse(resp.isValid());
        assertEquals("SIGNATURE_MISMATCH", resp.getReason());
    }

    @Test
    @DisplayName("Given null request, When validateHmac is called, Then throw IllegalArgumentException")
    void testValidateHmacNullRequest() {
        assertThrows(IllegalArgumentException.class, () -> service.validateHmac(null));
    }

    @Test
    @DisplayName("Given authorize request, When token signature matches client secret, Then return AUTHORIZED")
    void testAuthorizeSuccess() {
        // Rotate key for client
        service.rotateSecret(RotateSecretRequest.builder().keyName("CLIENT_INSTITUTION_A").algorithm("HmacSHA256").build());
        SecretKeyResponse key = service.getActiveSecret("CLIENT_INSTITUTION_A");

        String payload = "CLIENT_INSTITUTION_A:EXECUTE_ORDER:ORDER_BOOK_BTC_USDT";
        String signature = service.computeHmac(key.getSecretValue(), payload, "HmacSHA256");

        AuthorizeRequest req = AuthorizeRequest.builder()
                .clientId("CLIENT_INSTITUTION_A")
                .action("EXECUTE_ORDER")
                .resource("ORDER_BOOK_BTC_USDT")
                .tokenSignature(signature)
                .build();

        CryptoAuthorizationResponse resp = service.authorize(req);
        assertTrue(resp.isAuthorized());
        assertEquals("AUTHORIZED", resp.getStatusReason());
        assertEquals("CLIENT_INSTITUTION_A", resp.getClientId());
    }

    @Test
    @DisplayName("Given authorize request with invalid signature, When authorize is called, Then return UNAUTHORIZED_SIGNATURE")
    void testAuthorizeInvalidSignature() {
        AuthorizeRequest req = AuthorizeRequest.builder()
                .clientId("CLIENT_B")
                .action("READ")
                .resource("ACCOUNT")
                .tokenSignature("bad_sig")
                .build();

        CryptoAuthorizationResponse resp = service.authorize(req);
        assertFalse(resp.isAuthorized());
        assertEquals("UNAUTHORIZED_SIGNATURE", resp.getStatusReason());
    }

    @Test
    @DisplayName("Given null parameters, When authorize is called, Then throw IllegalArgumentException")
    void testAuthorizeNullParams() {
        assertThrows(IllegalArgumentException.class, () -> service.authorize(null));
        assertThrows(IllegalArgumentException.class, () -> service.authorize(AuthorizeRequest.builder().clientId(null).build()));
        assertThrows(IllegalArgumentException.class, () -> service.authorize(AuthorizeRequest.builder().clientId("C").action(null).build()));
        assertThrows(IllegalArgumentException.class, () -> service.authorize(AuthorizeRequest.builder().clientId("C").action("A").resource(null).build()));
    }

    @Test
    @DisplayName("Given computeHmac, When calculating HMAC with different algorithms or invalid inputs, Then handle accordingly")
    void testComputeHmac() {
        String hmacSha256 = service.computeHmac("secretKey123", "hello world", "HmacSHA256");
        assertNotNull(hmacSha256);
        assertFalse(hmacSha256.isEmpty());

        String hmacSha512 = service.computeHmac("secretKey123", "hello world", "HmacSHA512");
        assertNotNull(hmacSha512);
        assertNotEquals(hmacSha256, hmacSha512);

        // Default algo fallback
        String defaultHmac = service.computeHmac("secretKey123", "hello world", null);
        assertEquals(hmacSha256, defaultHmac);

        // Null checks
        assertThrows(IllegalArgumentException.class, () -> service.computeHmac(null, "hello", "HmacSHA256"));
        assertThrows(IllegalArgumentException.class, () -> service.computeHmac("key", null, "HmacSHA256"));

        // Invalid algorithm
        assertThrows(IllegalStateException.class, () -> service.computeHmac("key", "hello", "INVALID_ALGO_XYZ"));
    }
}
