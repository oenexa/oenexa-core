package org.oenexa.payment.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.payment.dto.request.FeeCalculationRequest;
import org.oenexa.payment.dto.request.InitiatePaymentRequest;
import org.oenexa.payment.dto.response.FeeCalculationResponse;
import org.oenexa.payment.dto.response.PaymentResponse;
import org.oenexa.payment.service.PaymentService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/initiate")
    public ResponseEntity<ApiResponse<PaymentResponse>> initiate(
            @Valid @RequestBody InitiatePaymentRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        PaymentResponse response = paymentService.initiatePayment(request, idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Payment initiated successfully", response));
    }

    @PostMapping("/fee/calculate")
    public ResponseEntity<ApiResponse<FeeCalculationResponse>> calculateFee(
            @Valid @RequestBody FeeCalculationRequest request
    ) {
        FeeCalculationResponse response = paymentService.calculateFeeDetails(request);
        return ResponseEntity.ok(ApiResponse.success("Fee calculated successfully", response));
    }

    @GetMapping("/{uuid}")
    public ResponseEntity<ApiResponse<PaymentResponse>> getPayment(@PathVariable("uuid") String uuid) {
        return ResponseEntity.ok(ApiResponse.success("Payment retrieved", paymentService.getPayment(uuid)));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<ApiResponse<List<PaymentResponse>>> getUserPayments(@PathVariable("userId") Long userId) {
        return ResponseEntity.ok(ApiResponse.success("User payments retrieved", paymentService.getUserPayments(userId)));
    }

    @PostMapping("/{uuid}/capture")
    public ResponseEntity<ApiResponse<PaymentResponse>> capturePayment(
            @PathVariable("uuid") String uuid,
            @RequestParam(value = "providerReference", required = false) String providerReference
    ) {
        return ResponseEntity.ok(ApiResponse.success("Payment captured", paymentService.capturePayment(uuid, providerReference)));
    }

    @PostMapping("/{uuid}/refund")
    public ResponseEntity<ApiResponse<PaymentResponse>> refundPayment(
            @PathVariable("uuid") String uuid,
            @RequestParam(value = "reason", required = false) String reason
    ) {
        return ResponseEntity.ok(ApiResponse.success("Payment refunded", paymentService.refundPayment(uuid, reason)));
    }
}
