package org.oenexa.payment.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.payment.dto.request.FeeCalculationRequest;
import org.oenexa.payment.dto.request.InitiatePaymentRequest;
import org.oenexa.payment.dto.response.FeeCalculationResponse;
import org.oenexa.payment.dto.response.PaymentResponse;
import org.oenexa.payment.entity.PaymentEntity;
import org.oenexa.payment.repository.fake.InMemoryPaymentRepository;
import org.oenexa.payment.service.PaymentService;
import org.oenexa.payment.service.impl.PaymentServiceImpl;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PaymentController BDD Test Suite - Zero Mockito")
class PaymentControllerTest {

    @Test
    @DisplayName("Given valid payment lifecycle requests, When initiate, capture, get, list, and refund execute, Then return expected ApiResponses")
    void testPaymentLifecycleEndpoints() {
        // Given
        PaymentService paymentService = new PaymentServiceImpl(new InMemoryPaymentRepository());
        PaymentController controller = new PaymentController(paymentService);

        InitiatePaymentRequest request = InitiatePaymentRequest.builder()
                .userId(1L)
                .type(PaymentEntity.PaymentType.SEPA)
                .direction(PaymentEntity.PaymentDirection.INBOUND)
                .amount(new BigDecimal("100.00"))
                .currency("EUR")
                .provider("Stripe")
                .metadata("{\"invoiceId\":\"INV-101\"}")
                .build();

        // When
        ResponseEntity<ApiResponse<PaymentResponse>> initiated = controller.initiate(request, "idem-ctrl-1");
        String paymentUuid = initiated.getBody().getData().getUuid();
        ResponseEntity<ApiResponse<PaymentResponse>> captured = controller.capturePayment(paymentUuid, "STRIPE-CH-1");
        ResponseEntity<ApiResponse<PaymentResponse>> fetched = controller.getPayment(paymentUuid);
        ResponseEntity<ApiResponse<List<PaymentResponse>>> list = controller.getUserPayments(1L);
        ResponseEntity<ApiResponse<PaymentResponse>> refunded = controller.refundPayment(paymentUuid, "Customer cancelled");

        // Then
        assertEquals(201, initiated.getStatusCode().value());
        assertEquals(new BigDecimal("0.00"), initiated.getBody().getData().getFee());
        assertEquals(PaymentEntity.PaymentStatus.COMPLETED, captured.getBody().getData().getStatus());
        assertEquals(paymentUuid, fetched.getBody().getData().getUuid());
        assertEquals(1, list.getBody().getData().size());
        assertEquals(PaymentEntity.PaymentStatus.REFUNDED, refunded.getBody().getData().getStatus());
    }

    @Test
    @DisplayName("Given valid FeeCalculationRequest, When calculateFee endpoint called, Then return 200 OK with fee breakdown")
    void testCalculateFeeEndpoint_Success() {
        // Given
        PaymentController controller = new PaymentController(new PaymentServiceImpl(new InMemoryPaymentRepository()));
        FeeCalculationRequest request = FeeCalculationRequest.builder()
                .type(PaymentEntity.PaymentType.CARD)
                .amount(new BigDecimal("200.00"))
                .build();

        // When
        ResponseEntity<ApiResponse<FeeCalculationResponse>> response = controller.calculateFee(request);

        // Then
        assertEquals(200, response.getStatusCode().value());
        FeeCalculationResponse data = response.getBody().getData();
        assertEquals(new BigDecimal("3.00"), data.getFee());
        assertEquals(new BigDecimal("0.015"), data.getEffectiveRate());
        assertEquals(new BigDecimal("203.00"), data.getTotalCharged());
    }
}
