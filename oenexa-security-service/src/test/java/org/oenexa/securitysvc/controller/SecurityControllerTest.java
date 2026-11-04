package org.oenexa.securitysvc.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.securitysvc.dto.*;
import org.oenexa.securitysvc.entity.SecretStatus;
import org.oenexa.securitysvc.repository.fake.InMemoryFraudEventRepository;
import org.oenexa.securitysvc.repository.fake.InMemoryHmacNonceRepository;
import org.oenexa.securitysvc.repository.fake.InMemorySecretKeyRepository;
import org.oenexa.securitysvc.repository.fake.InMemorySecurityEventRepository;
import org.oenexa.securitysvc.service.impl.FraudDetectionServiceImpl;
import org.oenexa.securitysvc.service.impl.SecurityVaultServiceImpl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SecurityControllerTest {

    private SecurityVaultServiceImpl securityVaultService;
    private FraudDetectionServiceImpl fraudDetectionService;
    private SecurityController controller;

    @BeforeEach
    void setUp() {
        InMemorySecretKeyRepository secretKeyRepo = new InMemorySecretKeyRepository();
        InMemoryHmacNonceRepository hmacNonceRepo = new InMemoryHmacNonceRepository();
        InMemoryFraudEventRepository fraudEventRepo = new InMemoryFraudEventRepository();
        InMemorySecurityEventRepository securityEventRepo = new InMemorySecurityEventRepository();

        securityVaultService = new SecurityVaultServiceImpl(secretKeyRepo, hmacNonceRepo);
        fraudDetectionService = new FraudDetectionServiceImpl(fraudEventRepo, securityEventRepo);
        controller = new SecurityController(securityVaultService, fraudDetectionService);
    }

    @Test
    @DisplayName("Given default constructor, When endpoints called, Then return responses safely")
    void testDefaultConstructor() {
        SecurityController defaultController = new SecurityController();
        assertNotNull(defaultController);

        ResponseEntity<ApiResponse<SecretKeyResponse>> r1 = defaultController.rotateSecret(new RotateSecretRequest());
        assertEquals(HttpStatus.CREATED, r1.getStatusCode());
        assertNull(r1.getBody().getData());

        ResponseEntity<ApiResponse<SecretKeyResponse>> r2 = defaultController.getActiveSecret("KEY");
        assertEquals(HttpStatus.OK, r2.getStatusCode());
        assertNull(r2.getBody().getData());

        ResponseEntity<ApiResponse<List<SecretKeyResponse>>> r3 = defaultController.getSecretHistory("KEY");
        assertEquals(HttpStatus.OK, r3.getStatusCode());
        assertTrue(r3.getBody().getData().isEmpty());

        ResponseEntity<ApiResponse<ValidateHmacResponse>> r4 = defaultController.validateHmac(new ValidateHmacRequest());
        assertEquals(HttpStatus.OK, r4.getStatusCode());
        assertNull(r4.getBody().getData());

        ResponseEntity<ApiResponse<CryptoAuthorizationResponse>> r5 = defaultController.authorize(new AuthorizeRequest());
        assertEquals(HttpStatus.OK, r5.getStatusCode());
        assertNull(r5.getBody().getData());

        ResponseEntity<ApiResponse<FraudAlertResponse>> r6 = defaultController.evaluateFraud("U1", "T1", BigDecimal.TEN);
        assertEquals(HttpStatus.OK, r6.getStatusCode());
        assertNull(r6.getBody().getData());

        ResponseEntity<ApiResponse<SecurityEventResponse>> r7 = defaultController.recordEvent("U1", "LOGIN", "1.1.1.1", "dev");
        assertEquals(HttpStatus.CREATED, r7.getStatusCode());
        assertNull(r7.getBody().getData());
    }

    @Test
    @DisplayName("Given valid rotation request, When rotateSecret is called, Then return 201 CREATED")
    void testRotateSecret() {
        RotateSecretRequest request = RotateSecretRequest.builder()
                .keyName("PAYMENT_GATEWAY_KEY")
                .algorithm("HmacSHA256")
                .validityDays(90)
                .build();

        ResponseEntity<ApiResponse<SecretKeyResponse>> response = controller.rotateSecret(request);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertTrue(response.getBody().isSuccess());
        assertNotNull(response.getBody().getData());
        assertEquals("PAYMENT_GATEWAY_KEY", response.getBody().getData().getKeyName());
    }

    @Test
    @DisplayName("Given active secret exists, When getActiveSecret and getSecretHistory are called, Then return 200 OK")
    void testGetActiveAndHistory() {
        RotateSecretRequest request = RotateSecretRequest.builder()
                .keyName("PAYMENT_GATEWAY_KEY")
                .algorithm("HmacSHA256")
                .build();
        controller.rotateSecret(request);

        ResponseEntity<ApiResponse<SecretKeyResponse>> activeResp = controller.getActiveSecret("PAYMENT_GATEWAY_KEY");
        assertEquals(HttpStatus.OK, activeResp.getStatusCode());
        assertEquals(SecretStatus.ACTIVE, activeResp.getBody().getData().getStatus());

        ResponseEntity<ApiResponse<List<SecretKeyResponse>>> histResp = controller.getSecretHistory("PAYMENT_GATEWAY_KEY");
        assertEquals(HttpStatus.OK, histResp.getStatusCode());
        assertEquals(1, histResp.getBody().getData().size());
    }

    @Test
    @DisplayName("Given validateHmac endpoint, When called with valid parameters, Then return 200 OK")
    void testValidateHmac() {
        RotateSecretRequest rotReq = RotateSecretRequest.builder()
                .keyName("API_KEY")
                .algorithm("HmacSHA256")
                .build();
        controller.rotateSecret(rotReq);
        SecretKeyResponse key = controller.getActiveSecret("API_KEY").getBody().getData();

        long now = System.currentTimeMillis();
        String nonce = "nonce-ctrl-1";
        String message = "testPayload:" + nonce + ":" + now;
        String sig = securityVaultService.computeHmac(key.getSecretValue(), message, "HmacSHA256");

        ValidateHmacRequest req = ValidateHmacRequest.builder()
                .clientId("CLIENT_1")
                .keyName("API_KEY")
                .payload("testPayload")
                .signature(sig)
                .nonce(nonce)
                .timestamp(now)
                .build();

        ResponseEntity<ApiResponse<ValidateHmacResponse>> response = controller.validateHmac(req);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody().getData().isValid());
    }

    @Test
    @DisplayName("Given authorize endpoint, When called, Then return 200 OK")
    void testAuthorize() {
        AuthorizeRequest req = AuthorizeRequest.builder()
                .clientId("CLIENT_AUTH_TEST")
                .action("READ")
                .resource("BALANCE")
                .tokenSignature("test-sig")
                .build();

        ResponseEntity<ApiResponse<CryptoAuthorizationResponse>> response = controller.authorize(req);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody().getData());
    }

    @Test
    @DisplayName("Given evaluateFraud endpoint, When called, Then return 200 OK with fraud score")
    void testEvaluateFraud() {
        ResponseEntity<ApiResponse<FraudAlertResponse>> response = controller.evaluateFraud("user-777", "tx-888", new BigDecimal("500000.00"));
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("FLAGGED", response.getBody().getData().getStatus());
    }

    @Test
    @DisplayName("Given recordEvent endpoint, When called, Then return 201 CREATED")
    void testRecordEvent() {
        ResponseEntity<ApiResponse<SecurityEventResponse>> response = controller.recordEvent("user-777", "MFA_FAILURE", "192.168.1.1", "iphone-15");
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertEquals("MFA_FAILURE", response.getBody().getData().getEventType());
    }
}
