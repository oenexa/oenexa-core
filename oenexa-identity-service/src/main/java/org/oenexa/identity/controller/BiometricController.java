package org.oenexa.identity.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.identity.dto.BiometricVerificationDto;
import org.oenexa.identity.dto.BiometricVerificationDtoRequest;
import org.oenexa.identity.service.BiometricVerificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/biometrics")
@RequiredArgsConstructor
public class BiometricController {

    private final BiometricVerificationService biometricService;

    @PostMapping("/verify")
    public ResponseEntity<ApiResponse<BiometricVerificationDto>> verifyBiometrics(
            @Valid @RequestBody BiometricVerificationDtoRequest request) {
        BiometricVerificationDto result = biometricService.verifyBiometrics(request);
        return ResponseEntity.ok(ApiResponse.success("Biometric verification completed", result));
    }

    @GetMapping("/customer/{customerId}")
    public ResponseEntity<ApiResponse<List<BiometricVerificationDto>>> getVerificationsByCustomer(
            @PathVariable("customerId") String customerId) {
        List<BiometricVerificationDto> list = biometricService.getVerificationsByCustomer(customerId);
        return ResponseEntity.ok(ApiResponse.success("Biometric records retrieved", list));
    }
}
