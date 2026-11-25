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

@DisplayName("SecurityController BDD Test Suite")
class SecurityControllerTest {

    private SecurityVaultServiceImpl securityVaultService;
    private SecurityController controller;

    @BeforeEach
    void setUp() {
        securityVaultService = new SecurityVaultServiceImpl(
                new InMemorySecretKeyRepository(), new InMemoryHmacNonceRepository());
        FraudDetectionServiceImpl fraudDetectionService = new FraudDetectionServiceImpl(
                new InMemoryFraudEventRepository(), new InMemorySecurityEventRepository());
        controller = new SecurityController(securityVaultService, fraudDetectionService);
    }

    @Test
    @DisplayName("Given valid rotation, active lookup, and history endpoints, When called, Then return secret metadata with reads masked")
    void testRotateActiveAndHistory() {
        // Given
        RotateSecretRequest request = RotateSecretRequest.builder()
                .keyName("PAYMENT_GATEWAY_KEY")
                .algorithm("HmacSHA256")
                .validityDays(90)
                .build();

        // When
        ResponseEntity<ApiResponse<SecretKeyResponse>> created = controller.rotateSecret(request);
        ResponseEntity<ApiResponse<SecretKeyResponse>> activeResp = controller.getActiveSecret("PAYMENT_GATEWAY_KEY");
        ResponseEntity<ApiResponse<List<SecretKeyResponse>>> histResp = controller.getSecretHistory("PAYMENT_GATEWAY_KEY");

        // Then
        assertEquals(HttpStatus.CREATED, created.getStatusCode());
        assertNotEquals("********", created.getBody().getData().getSecretValue());
        assertEquals(SecretStatus.ACTIVE, activeResp.getBody().getData().getStatus());
        assertEquals("********", activeResp.getBody().getData().getSecretValue());
        assertEquals(1, histResp.getBody().getData().size());
    }

    @Test
    @DisplayName("Given rotated key, When validateHmac and authorize called, Then validate signatures cleanly")
    void testValidateHmacAndAuthorize() {
        // Given
        SecretKeyResponse key = controller.rotateSecret(RotateSecretRequest.builder()
                .keyName("API_KEY")
                .algorithm("HmacSHA256")
                .build()).getBody().getData();

        long now = System.currentTimeMillis();
        String nonce = "nonce-ctrl-1";
        String sig = securityVaultService.computeHmac(key.getSecretValue(), "testPayload:" + nonce + ":" + now, "HmacSHA256");

        // When
        ResponseEntity<ApiResponse<ValidateHmacResponse>> hmacResp = controller.validateHmac(ValidateHmacRequest.builder()
                .clientId("CLIENT_1").keyName("API_KEY").payload("testPayload").signature(sig).nonce(nonce).timestamp(now).build());
        ResponseEntity<ApiResponse<CryptoAuthorizationResponse>> authResp = controller.authorize(AuthorizeRequest.builder()
                .clientId("CLIENT_AUTH_TEST").action("READ").resource("BALANCE").tokenSignature("test-sig").build());

        // Then
        assertEquals(HttpStatus.OK, hmacResp.getStatusCode());
        assertTrue(hmacResp.getBody().getData().isValid());
        assertEquals(HttpStatus.OK, authResp.getStatusCode());
        assertFalse(authResp.getBody().getData().isAuthorized());
    }

    @Test
    @DisplayName("Given fraud evaluation and security event requests, When called, Then persist and return 200/201")
    void testFraudAndEventEndpoints() {
        // When
        ResponseEntity<ApiResponse<FraudAlertResponse>> fraudResp =
                controller.evaluateFraud("user-777", "tx-888", new BigDecimal("500000.00"));
        ResponseEntity<ApiResponse<SecurityEventResponse>> evtResp =
                controller.recordEvent("user-777", "MFA_FAILURE", "192.168.1.1", "iphone-15");

        // Then
        assertEquals(HttpStatus.OK, fraudResp.getStatusCode());
        assertEquals("FLAGGED", fraudResp.getBody().getData().getStatus());
        assertEquals(HttpStatus.CREATED, evtResp.getStatusCode());
        assertEquals("MFA_FAILURE", evtResp.getBody().getData().getEventType());
    }
}
