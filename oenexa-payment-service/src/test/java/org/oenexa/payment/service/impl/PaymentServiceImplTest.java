package org.oenexa.payment.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.payment.dto.request.FeeCalculationRequest;
import org.oenexa.payment.dto.request.InitiatePaymentRequest;
import org.oenexa.payment.dto.response.FeeCalculationResponse;
import org.oenexa.payment.dto.response.PaymentResponse;
import org.oenexa.payment.entity.PaymentEntity;
import org.oenexa.payment.repository.fake.InMemoryPaymentRepository;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PaymentServiceImpl BDD Test Suite - Zero Mockito")
class PaymentServiceImplTest {

    private InMemoryPaymentRepository repository;
    private PaymentServiceImpl paymentService;

    @BeforeEach
    void setUp() {
        repository = new InMemoryPaymentRepository();
        paymentService = new PaymentServiceImpl(repository);
    }

    @Test
    @DisplayName("Given payment types and amounts, When calculateFee and calculateFeeDetails invoked, Then enforce fee tiers")
    void testCalculateFeeAndDetails() {
        assertEquals(new BigDecimal("1.50"), paymentService.calculateFee(PaymentEntity.PaymentType.CARD, new BigDecimal("100.00")));
        assertEquals(new BigDecimal("0.00"), paymentService.calculateFee(PaymentEntity.PaymentType.SEPA, new BigDecimal("100.00")));

        FeeCalculationResponse card = paymentService.calculateFeeDetails(FeeCalculationRequest.builder()
                .type(PaymentEntity.PaymentType.CARD).amount(new BigDecimal("400.00")).build());
        assertEquals(new BigDecimal("6.00"), card.getFee());
        assertEquals(new BigDecimal("0.015"), card.getEffectiveRate());

        FeeCalculationResponse sepa = paymentService.calculateFeeDetails(FeeCalculationRequest.builder()
                .type(PaymentEntity.PaymentType.SEPA).amount(new BigDecimal("400.00")).build());
        assertEquals(new BigDecimal("0.00"), sepa.getFee());
        assertEquals(BigDecimal.ZERO, sepa.getEffectiveRate());

        assertThrows(IllegalArgumentException.class, () -> paymentService.calculateFee(PaymentEntity.PaymentType.CARD, null));
        assertThrows(IllegalArgumentException.class, () -> paymentService.calculateFee(PaymentEntity.PaymentType.CARD, BigDecimal.ZERO));
        assertThrows(IllegalArgumentException.class, () -> paymentService.calculateFee(PaymentEntity.PaymentType.CARD, new BigDecimal("-1")));
        assertThrows(IllegalArgumentException.class, () -> paymentService.calculateFeeDetails(null));
        assertThrows(IllegalArgumentException.class, () -> paymentService.calculateFeeDetails(FeeCalculationRequest.builder().build()));
    }

    @Test
    @DisplayName("Given INBOUND, OUTBOUND, idempotency keys, and raw payment requests, When initiated, Then persist cleanly")
    void testInitiateAndIdempotency() {
        // Raw initiation
        PaymentEntity raw = paymentService.initiatePayment(10L, PaymentEntity.PaymentType.CARD,
                PaymentEntity.PaymentDirection.INBOUND, new BigDecimal("200.00"), "USD");
        assertEquals(new BigDecimal("3.00"), raw.getFee());
        assertEquals(PaymentEntity.PaymentStatus.INITIATED, raw.getStatus());

        // INBOUND & idempotent replay
        InitiatePaymentRequest req = InitiatePaymentRequest.builder()
                .userId(20L).type(PaymentEntity.PaymentType.CARD).direction(PaymentEntity.PaymentDirection.INBOUND)
                .amount(new BigDecimal("1000.00")).currency("EUR").provider("Adyen").build();
        PaymentResponse first = paymentService.initiatePayment(req, "idem-1");
        PaymentResponse replay = paymentService.initiatePayment(req, "idem-1");
        assertEquals(first.getUuid(), replay.getUuid());
        assertEquals(new BigDecimal("985.00"), first.getNetAmount());

        // Blank idempotency key & OUTBOUND
        PaymentResponse outbound = paymentService.initiatePayment(InitiatePaymentRequest.builder()
                .userId(30L).type(PaymentEntity.PaymentType.CARD).direction(PaymentEntity.PaymentDirection.OUTBOUND)
                .amount(new BigDecimal("500.00")).currency("GBP").build(), "   ");
        assertEquals(new BigDecimal("507.50"), outbound.getNetAmount());
    }

    @Test
    @DisplayName("Given persisted payment lifecycle and error conditions, When capture, refund, lookup, and validation run, Then enforce state machine")
    void testLifecycleStateMachineAndValidation() {
        // Validation errors
        assertThrows(IllegalArgumentException.class, () -> paymentService.initiatePayment(null));
        assertThrows(IllegalArgumentException.class, () -> paymentService.initiatePayment(
                1L, PaymentEntity.PaymentType.CARD, PaymentEntity.PaymentDirection.INBOUND, null, "USD"));
        assertThrows(IllegalArgumentException.class, () -> paymentService.initiatePayment(
                1L, PaymentEntity.PaymentType.CARD, PaymentEntity.PaymentDirection.INBOUND, BigDecimal.ZERO, "USD"));
        assertThrows(IllegalArgumentException.class, () -> paymentService.initiatePayment(
                1L, PaymentEntity.PaymentType.CARD, PaymentEntity.PaymentDirection.INBOUND, BigDecimal.TEN, "  "));
        assertThrows(IllegalArgumentException.class, () -> paymentService.initiatePayment(
                1L, PaymentEntity.PaymentType.CARD, PaymentEntity.PaymentDirection.INBOUND, BigDecimal.TEN, null));
        assertThrows(IllegalArgumentException.class, () -> paymentService.initiatePayment(
                null, PaymentEntity.PaymentType.CARD, PaymentEntity.PaymentDirection.INBOUND, BigDecimal.TEN, "USD"));
        assertThrows(IllegalArgumentException.class, () -> paymentService.initiatePayment(
                1L, null, PaymentEntity.PaymentDirection.INBOUND, BigDecimal.TEN, "USD"));
        assertThrows(IllegalArgumentException.class, () -> paymentService.initiatePayment(
                1L, PaymentEntity.PaymentType.CARD, null, BigDecimal.TEN, "USD"));

        assertThrows(IllegalArgumentException.class, () -> paymentService.getPayment("  "));
        assertThrows(IllegalArgumentException.class, () -> paymentService.getPayment(null));
        assertThrows(IllegalArgumentException.class, () -> paymentService.getUserPayments(null));
        assertThrows(ResourceNotFoundException.class, () -> paymentService.getPayment("missing"));
        assertThrows(ResourceNotFoundException.class, () -> paymentService.capturePayment("missing", "r"));
        assertThrows(ResourceNotFoundException.class, () -> paymentService.refundPayment("missing", "r"));

        // State transitions + idempotent capture + refund on COMPLETED vs INITIATED + Kafka error resilience
        KafkaTemplate<String, Object> failingKafka = new KafkaTemplate<>(
                new DefaultKafkaProducerFactory<>(Map.of("bootstrap.servers", "localhost:1"))) {
            @Override
            public java.util.concurrent.CompletableFuture<org.springframework.kafka.support.SendResult<String, Object>> send(
                    String topic, String key, Object data) {
                throw new IllegalStateException("Broker down");
            }
        };
        PaymentServiceImpl kafkaSvc = new PaymentServiceImpl(repository, failingKafka);
        PaymentResponse created = kafkaSvc.initiatePayment(InitiatePaymentRequest.builder()
                .userId(40L).type(PaymentEntity.PaymentType.SEPA).direction(PaymentEntity.PaymentDirection.INBOUND)
                .amount(new BigDecimal("100.00")).currency("EUR").build());

        assertThrows(BusinessException.class, () -> kafkaSvc.refundPayment(created.getUuid(), "too early"));

        // Capture PROCESSING works too
        PaymentEntity raw = repository.findByUuid(created.getUuid()).orElseThrow();
        raw.setStatus(PaymentEntity.PaymentStatus.PROCESSING);
        repository.save(raw);
        PaymentResponse captured = kafkaSvc.capturePayment(created.getUuid(), "  ");
        assertEquals(PaymentEntity.PaymentStatus.COMPLETED, captured.getStatus());
        // Idempotent second capture returns COMPLETED immediately
        assertEquals(PaymentEntity.PaymentStatus.COMPLETED, kafkaSvc.capturePayment(created.getUuid(), "REF-2").getStatus());

        // Refund & conflict when capturing a REFUNDED payment
        PaymentResponse refunded = kafkaSvc.refundPayment(created.getUuid(), null);
        assertEquals(PaymentEntity.PaymentStatus.REFUNDED, refunded.getStatus());
        assertThrows(BusinessException.class, () -> kafkaSvc.capturePayment(created.getUuid(), "REF-3"));
    }
}
