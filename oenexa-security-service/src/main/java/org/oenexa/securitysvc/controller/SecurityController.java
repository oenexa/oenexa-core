package org.oenexa.securitysvc.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.securitysvc.dto.*;
import org.oenexa.securitysvc.service.FraudDetectionService;
import org.oenexa.securitysvc.service.SecurityVaultService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/security")
@RequiredArgsConstructor
public class SecurityController {

    private final SecurityVaultService securityVaultService;
    private final FraudDetectionService fraudDetectionService;

    @PostMapping("/vault/rotate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<SecretKeyResponse>> rotateSecret(
            @Valid @RequestBody RotateSecretRequest request
    ) {
        SecretKeyResponse response = securityVaultService.rotateSecret(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Secret key rotated cleanly", response));
    }

    @GetMapping("/vault/{keyName}/active")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<SecretKeyResponse>> getActiveSecret(@PathVariable("keyName") String keyName) {
        SecretKeyResponse response = securityVaultService.getActiveSecret(keyName);
        return ResponseEntity.ok(ApiResponse.success("Active secret key metadata retrieved", response));
    }

    @GetMapping("/vault/{keyName}/history")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<List<SecretKeyResponse>>> getSecretHistory(@PathVariable("keyName") String keyName) {
        List<SecretKeyResponse> history = securityVaultService.getSecretHistory(keyName);
        return ResponseEntity.ok(ApiResponse.success("Secret key history retrieved", history));
    }

    @PostMapping("/hmac/validate")
    public ResponseEntity<ApiResponse<ValidateHmacResponse>> validateHmac(
            @Valid @RequestBody ValidateHmacRequest request
    ) {
        ValidateHmacResponse response = securityVaultService.validateHmac(request);
        return ResponseEntity.ok(ApiResponse.success("HMAC validation processed", response));
    }

    @PostMapping("/authorize")
    public ResponseEntity<ApiResponse<CryptoAuthorizationResponse>> authorize(
            @Valid @RequestBody AuthorizeRequest request
    ) {
        CryptoAuthorizationResponse response = securityVaultService.authorize(request);
        return ResponseEntity.ok(ApiResponse.success("Crypto authorization processed", response));
    }

    @PostMapping("/fraud/evaluate")
    public ResponseEntity<ApiResponse<FraudAlertResponse>> evaluateFraud(
            @RequestParam("userId") String userId,
            @RequestParam("transactionId") String transactionId,
            @RequestParam(value = "amount", required = false) BigDecimal amount
    ) {
        FraudAlertResponse alert = fraudDetectionService.evaluateTransaction(userId, transactionId, amount);
        return ResponseEntity.ok(ApiResponse.success("Fraud evaluation completed", alert));
    }

    @PostMapping("/events")
    public ResponseEntity<ApiResponse<SecurityEventResponse>> recordEvent(
            @RequestParam("userId") String userId,
            @RequestParam("eventType") String eventType,
            @RequestParam(value = "ipAddress", required = false) String ipAddress,
            @RequestParam(value = "deviceId", required = false) String deviceId
    ) {
        SecurityEventResponse event = fraudDetectionService.recordSecurityEvent(userId, eventType, ipAddress, deviceId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Security event recorded", event));
    }
}
