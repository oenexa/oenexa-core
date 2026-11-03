package org.oenexa.payment.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.payment.dto.request.FeeCalculationRequest;
import org.oenexa.payment.dto.request.InitiatePaymentRequest;
import org.oenexa.payment.dto.response.FeeCalculationResponse;
import org.oenexa.payment.dto.response.PaymentResponse;
import org.oenexa.payment.entity.PaymentEntity;
import org.oenexa.payment.service.PaymentService;
import org.oenexa.payment.service.impl.PaymentServiceImpl;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PaymentController BDD Test Suite - Zero Mockito")
class PaymentControllerTest {

    @Test
    @DisplayName("Given valid InitiatePaymentRequest, When initiate endpoint is called, Then return 201 CREATED with ApiResponse envelope")
    void testInitiateEndpoint_Success() {
        // Given: Real PaymentServiceImpl instance (Zero Mockito policy)
        PaymentService paymentService = new PaymentServiceImpl();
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
        ResponseEntity<ApiResponse<PaymentResponse>> response = controller.initiate(request);

        // Then
        assertNotNull(response);
        assertEquals(201, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals("Payment initiated successfully", response.getBody().getMessage());

        PaymentResponse data = response.getBody().getData();
        assertNotNull(data);
        assertEquals(1L, data.getUserId());
        assertEquals(PaymentEntity.PaymentType.SEPA, data.getPaymentType());
        assertEquals(PaymentEntity.PaymentDirection.INBOUND, data.getPaymentDirection());
        assertEquals(new BigDecimal("100.00"), data.getAmount());
        assertEquals("EUR", data.getCurrency());
        assertEquals(new BigDecimal("0.00"), data.getFee());
        assertEquals(new BigDecimal("100.00"), data.getNetAmount());
        assertEquals("Stripe", data.getProvider());
        assertEquals(PaymentEntity.PaymentStatus.INITIATED, data.getStatus());
        assertNotNull(data.getUuid());
        assertNotNull(data.getCreatedAt());
        assertNotNull(data.getUpdatedAt());
    }

    @Test
    @DisplayName("Given valid FeeCalculationRequest, When calculateFee endpoint is called, Then return 200 OK with fee breakdown")
    void testCalculateFeeEndpoint_Success() {
        // Given
        PaymentService paymentService = new PaymentServiceImpl();
        PaymentController controller = new PaymentController(paymentService);

        FeeCalculationRequest request = FeeCalculationRequest.builder()
                .type(PaymentEntity.PaymentType.CARD)
                .amount(new BigDecimal("200.00"))
                .build();

        // When
        ResponseEntity<ApiResponse<FeeCalculationResponse>> response = controller.calculateFee(request);

        // Then
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());

        FeeCalculationResponse data = response.getBody().getData();
        assertNotNull(data);
        assertEquals(PaymentEntity.PaymentType.CARD, data.getPaymentType());
        assertEquals(new BigDecimal("200.00"), data.getAmount());
        assertEquals(new BigDecimal("3.00"), data.getFee());
        assertEquals(new BigDecimal("0.015"), data.getEffectiveRate());
        assertEquals(new BigDecimal("203.00"), data.getTotalCharged());
    }
}
