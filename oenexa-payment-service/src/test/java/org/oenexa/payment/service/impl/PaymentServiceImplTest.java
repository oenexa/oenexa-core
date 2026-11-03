package org.oenexa.payment.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.payment.dto.request.FeeCalculationRequest;
import org.oenexa.payment.dto.request.InitiatePaymentRequest;
import org.oenexa.payment.dto.response.FeeCalculationResponse;
import org.oenexa.payment.dto.response.PaymentResponse;
import org.oenexa.payment.entity.PaymentEntity;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PaymentServiceImpl Test Suite - Zero Mockito")
class PaymentServiceImplTest {

    private PaymentServiceImpl paymentService;

    @BeforeEach
    void setUp() {
        paymentService = new PaymentServiceImpl();
    }

    @Test
    @DisplayName("Given payment types and positive amount, When calculateFee is invoked, Then CARD has 1.5% fee and SEPA/ACH have zero fee")
    void testCalculateFee() {
        BigDecimal amount = new BigDecimal("100.00");

        BigDecimal cardFee = paymentService.calculateFee(PaymentEntity.PaymentType.CARD, amount);
        BigDecimal sepaFee = paymentService.calculateFee(PaymentEntity.PaymentType.SEPA, amount);
        BigDecimal achFee = paymentService.calculateFee(PaymentEntity.PaymentType.ACH, new BigDecimal("250.00"));
        BigDecimal swiftFee = paymentService.calculateFee(PaymentEntity.PaymentType.SWIFT, new BigDecimal("500.00"));

        assertEquals(new BigDecimal("1.50"), cardFee);
        assertEquals(new BigDecimal("0.00"), sepaFee);
        assertEquals(new BigDecimal("0.00"), achFee);
        assertEquals(new BigDecimal("0.00"), swiftFee);
    }

    @Test
    @DisplayName("Given null or non-positive amount, When calculateFee is called, Then IllegalArgumentException is thrown")
    void testCalculateFee_InvalidAmount() {
        assertThrows(IllegalArgumentException.class, () ->
                paymentService.calculateFee(PaymentEntity.PaymentType.CARD, null));

        assertThrows(IllegalArgumentException.class, () ->
                paymentService.calculateFee(PaymentEntity.PaymentType.CARD, BigDecimal.ZERO));

        assertThrows(IllegalArgumentException.class, () ->
                paymentService.calculateFee(PaymentEntity.PaymentType.CARD, new BigDecimal("-10.00")));
    }

    @Test
    @DisplayName("Given FeeCalculationRequest, When calculateFeeDetails is invoked, Then return structured calculation response")
    void testCalculateFeeDetails_Success() {
        FeeCalculationRequest request = FeeCalculationRequest.builder()
                .type(PaymentEntity.PaymentType.CARD)
                .amount(new BigDecimal("400.00"))
                .build();

        FeeCalculationResponse response = paymentService.calculateFeeDetails(request);

        assertNotNull(response);
        assertEquals(PaymentEntity.PaymentType.CARD, response.getPaymentType());
        assertEquals(new BigDecimal("400.00"), response.getAmount());
        assertEquals(new BigDecimal("6.00"), response.getFee());
        assertEquals(new BigDecimal("0.015"), response.getEffectiveRate());
        assertEquals(new BigDecimal("406.00"), response.getTotalCharged());
    }

    @Test
    @DisplayName("Given null FeeCalculationRequest, When calculateFeeDetails is invoked, Then throw IllegalArgumentException")
    void testCalculateFeeDetails_NullRequest() {
        assertThrows(IllegalArgumentException.class, () ->
                paymentService.calculateFeeDetails(null));
    }

    @Test
    @DisplayName("Given valid initiation parameters, When initiatePayment is invoked, Then PaymentEntity is created with fee and INITIATED status")
    void testInitiatePayment_Raw() {
        Long userId = 10L;
        PaymentEntity.PaymentType type = PaymentEntity.PaymentType.CARD;
        PaymentEntity.PaymentDirection direction = PaymentEntity.PaymentDirection.INBOUND;
        BigDecimal amount = new BigDecimal("200.00");
        String currency = "USD";

        PaymentEntity payment = paymentService.initiatePayment(userId, type, direction, amount, currency);

        assertNotNull(payment);
        assertNotNull(payment.getUuid());
        assertEquals(10L, payment.getUserId());
        assertEquals(PaymentEntity.PaymentType.CARD, payment.getPaymentType());
        assertEquals(PaymentEntity.PaymentDirection.INBOUND, payment.getPaymentDirection());
        assertEquals(new BigDecimal("200.00"), payment.getAmount());
        assertEquals("USD", payment.getCurrency());
        assertEquals(new BigDecimal("3.00"), payment.getFee());
        assertEquals(PaymentEntity.PaymentStatus.INITIATED, payment.getStatus());
        assertEquals(0L, payment.getVersion());
        assertNotNull(payment.getCreatedAt());
        assertNotNull(payment.getUpdatedAt());
    }

    @Test
    @DisplayName("Given InitiatePaymentRequest for INBOUND, When initiatePayment is called, Then netAmount is amount minus fee")
    void testInitiatePayment_Dto_Inbound() {
        InitiatePaymentRequest request = InitiatePaymentRequest.builder()
                .userId(20L)
                .type(PaymentEntity.PaymentType.CARD)
                .direction(PaymentEntity.PaymentDirection.INBOUND)
                .amount(new BigDecimal("1000.00"))
                .currency("EUR")
                .provider("Adyen")
                .metadata("{\"ref\":\"TX-99\"}")
                .build();

        PaymentResponse response = paymentService.initiatePayment(request);

        assertNotNull(response);
        assertEquals(20L, response.getUserId());
        assertEquals(new BigDecimal("1000.00"), response.getAmount());
        assertEquals(new BigDecimal("15.00"), response.getFee());
        assertEquals(new BigDecimal("985.00"), response.getNetAmount());
        assertEquals("Adyen", response.getProvider());
        assertNotNull(response.getUuid());
    }

    @Test
    @DisplayName("Given InitiatePaymentRequest for OUTBOUND, When initiatePayment is called, Then netAmount is amount plus fee")
    void testInitiatePayment_Dto_Outbound() {
        InitiatePaymentRequest request = InitiatePaymentRequest.builder()
                .userId(30L)
                .type(PaymentEntity.PaymentType.CARD)
                .direction(PaymentEntity.PaymentDirection.OUTBOUND)
                .amount(new BigDecimal("500.00"))
                .currency("GBP")
                .build();

        PaymentResponse response = paymentService.initiatePayment(request);

        assertNotNull(response);
        assertEquals(30L, response.getUserId());
        assertEquals(new BigDecimal("500.00"), response.getAmount());
        assertEquals(new BigDecimal("7.50"), response.getFee());
        assertEquals(new BigDecimal("507.50"), response.getNetAmount());
    }

    @Test
    @DisplayName("Given null InitiatePaymentRequest, When initiatePayment is called, Then throw IllegalArgumentException")
    void testInitiatePayment_NullRequest() {
        assertThrows(IllegalArgumentException.class, () ->
                paymentService.initiatePayment((InitiatePaymentRequest) null));
    }

    @Test
    @DisplayName("Given invalid raw parameters (null/zero amount, null/blank currency), When initiatePayment is called, Then throw IllegalArgumentException")
    void testInitiatePayment_InvalidRawParams() {
        assertThrows(IllegalArgumentException.class, () ->
                paymentService.initiatePayment(1L, PaymentEntity.PaymentType.CARD, PaymentEntity.PaymentDirection.INBOUND, null, "USD"));

        assertThrows(IllegalArgumentException.class, () ->
                paymentService.initiatePayment(1L, PaymentEntity.PaymentType.CARD, PaymentEntity.PaymentDirection.INBOUND, BigDecimal.ZERO, "USD"));

        assertThrows(IllegalArgumentException.class, () ->
                paymentService.initiatePayment(1L, PaymentEntity.PaymentType.CARD, PaymentEntity.PaymentDirection.INBOUND, new BigDecimal("-5.00"), "USD"));

        assertThrows(IllegalArgumentException.class, () ->
                paymentService.initiatePayment(1L, PaymentEntity.PaymentType.CARD, PaymentEntity.PaymentDirection.INBOUND, new BigDecimal("10.00"), null));

        assertThrows(IllegalArgumentException.class, () ->
                paymentService.initiatePayment(1L, PaymentEntity.PaymentType.CARD, PaymentEntity.PaymentDirection.INBOUND, new BigDecimal("10.00"), "   "));
    }
}
