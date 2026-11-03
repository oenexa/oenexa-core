package org.oenexa.securitysvc.controller;

import jakarta.validation.Valid;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.securitysvc.dto.*;
import org.oenexa.securitysvc.service.FraudDetectionService;
import org.oenexa.securitysvc.service.SecurityVaultService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/security")
public class SecurityController {

    private final SecurityVaultService securityVaultService;
    private final FraudDetectionService fraudDetectionService;

    public SecurityController() {
        this.securityVaultService = null;
        this.fraudDetectionService = null;
    }

    @Autowired
    public SecurityController(SecurityVaultService securityVaultService,
                              FraudDetectionService fraudDetectionService) {
        this.securityVaultService = securityVaultService;
        this.fraudDetectionService = fraudDetectionService;
    }

    @PostMapping("/vault/rotate")
    public ResponseEntity<ApiResponse<SecretKeyResponse>> rotateSecret(@Valid @RequestBody RotateSecretRequest request) {
        SecretKeyResponse response = securityVaultService != null ? securityVaultService.rotateSecret(request) : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Secret rotated successfully", response));
    }

    @GetMapping("/vault/{keyName}/active")
    public ResponseEntity<ApiResponse<SecretKeyResponse>> getActiveSecret(@PathVariable("keyName") String keyName) {
        SecretKeyResponse response = securityVaultService != null ? securityVaultService.getActiveSecret(keyName) : null;
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @GetMapping("/vault/{keyName}/history")
    public ResponseEntity<ApiResponse<List<SecretKeyResponse>>> getSecretHistory(@PathVariable("keyName") String keyName) {
        List<SecretKeyResponse> response = securityVaultService != null ? securityVaultService.getSecretHistory(keyName) : List.of();
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/hmac/validate")
    public ResponseEntity<ApiResponse<ValidateHmacResponse>> validateHmac(@Valid @RequestBody ValidateHmacRequest request) {
        ValidateHmacResponse response = securityVaultService != null ? securityVaultService.validateHmac(request) : null;
        return ResponseEntity.ok(ApiResponse.success("HMAC validation processed", response));
    }

    @PostMapping("/authorize")
    public ResponseEntity<ApiResponse<CryptoAuthorizationResponse>> authorize(@Valid @RequestBody AuthorizeRequest request) {
        CryptoAuthorizationResponse response = securityVaultService != null ? securityVaultService.authorize(request) : null;
        return ResponseEntity.ok(ApiResponse.success("Cryptographic authorization evaluated", response));
    }

    @PostMapping("/fraud/evaluate")
    public ResponseEntity<ApiResponse<FraudAlertResponse>> evaluateFraud(
            @RequestParam("userId") String userId,
            @RequestParam("transactionId") String transactionId,
            @RequestParam(value = "amount", required = false) BigDecimal amount) {
        FraudAlertResponse response = fraudDetectionService != null
                ? fraudDetectionService.evaluateTransaction(userId, transactionId, amount)
                : null;
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PostMapping("/events")
    public ResponseEntity<ApiResponse<SecurityEventResponse>> recordEvent(
            @RequestParam("userId") String userId,
            @RequestParam("eventType") String eventType,
            @RequestParam(value = "ipAddress", required = false) String ipAddress,
            @RequestParam(value = "deviceId", required = false) String deviceId) {
        SecurityEventResponse response = fraudDetectionService != null
                ? fraudDetectionService.recordSecurityEvent(userId, eventType, ipAddress, deviceId)
                : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Security event recorded", response));
    }
}
