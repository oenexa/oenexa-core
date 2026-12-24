package org.oenexa.payment.service.impl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.payment.dto.request.InitiatePaymentRequest;
import org.oenexa.payment.entity.PaymentEntity;
import org.oenexa.payment.repository.PaymentRepository;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PaymentServiceImpl: Dynamic Fee Rate & Kafka Failure Edge Coverage for 100% JaCoCo")
class PaymentServiceEdgeCoverageTest {

    @Test
    @DisplayName("Given dynamic fee rate updates and null type lookups, when resolving fees, then configured rates apply and invalid inputs fail fast")
    void givenDynamicFeeUpdates_whenResolvingFeeRates_thenAppliesAndValidates() {
        PaymentRepository repo = createInMemoryRepo();
        PaymentServiceImpl service = new PaymentServiceImpl(repo);

        assertEquals(BigDecimal.ZERO, service.resolveFeeRate(null));
        service.updateFeeRate(PaymentEntity.PaymentType.CARD, new BigDecimal("0.025"));
        assertEquals(new BigDecimal("0.025"), service.resolveFeeRate(PaymentEntity.PaymentType.CARD));

        assertThrows(IllegalArgumentException.class,
                () -> service.updateFeeRate(null, new BigDecimal("0.01")));
        assertThrows(IllegalArgumentException.class,
                () -> service.updateFeeRate(PaymentEntity.PaymentType.CARD, null));
        assertThrows(IllegalArgumentException.class,
                () -> service.updateFeeRate(PaymentEntity.PaymentType.CARD, new BigDecimal("-0.01")));
        assertThrows(IllegalArgumentException.class,
                () -> service.updateFeeRate(PaymentEntity.PaymentType.CARD, new BigDecimal("1.50")));
    }

    @Test
    @DisplayName("Given a failing KafkaTemplate, when initiating a payment, then exception is caught and payment still succeeds")
    void givenFailingKafkaTemplate_whenInitiatingPayment_thenCatchesAndReturnsPayment() {
        PaymentRepository repo = createInMemoryRepo();
        KafkaTemplate<String, Object> failingKafka = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(Map.of())) {
            @Override
            public CompletableFuture<SendResult<String, Object>> send(String topic, String key, Object data) {
                throw new RuntimeException("Kafka broker unreachable");
            }
        };

        PaymentServiceImpl service = new PaymentServiceImpl(repo, failingKafka);
        var response = service.initiatePayment(new InitiatePaymentRequest(
                10L,
                PaymentEntity.PaymentType.CARD,
                PaymentEntity.PaymentDirection.values()[0],
                new BigDecimal("250.00"),
                "USD",
                "STRIPE",
                "Card deposit"
        ));

        assertNotNull(response);
        assertEquals(PaymentEntity.PaymentStatus.INITIATED, response.getStatus());

        var captured = service.capturePayment(response.getUuid(), "prov-ref-1");
        assertEquals(PaymentEntity.PaymentStatus.COMPLETED, captured.getStatus());

        // Succeeding KafkaTemplate path so normal post-send completion is covered
        KafkaTemplate<String, Object> okKafka = new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(Map.of())) {
            @Override
            public CompletableFuture<SendResult<String, Object>> send(String topic, String key, Object data) {
                return CompletableFuture.completedFuture(null);
            }
        };
        PaymentServiceImpl okService = new PaymentServiceImpl(createInMemoryRepo(), okKafka);
        var okResp = okService.initiatePayment(new InitiatePaymentRequest(
                11L,
                PaymentEntity.PaymentType.CARD,
                PaymentEntity.PaymentDirection.values()[0],
                new BigDecimal("100.00"),
                "USD",
                "STRIPE",
                "Card deposit ok"
        ));
        assertEquals(PaymentEntity.PaymentStatus.INITIATED, okResp.getStatus());
    }

    private static PaymentRepository createInMemoryRepo() {
        java.util.Map<String, PaymentEntity> store = new java.util.concurrent.ConcurrentHashMap<>();
        return (PaymentRepository) Proxy.newProxyInstance(
                PaymentRepository.class.getClassLoader(),
                new Class<?>[]{PaymentRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "save" -> {
                        PaymentEntity e = (PaymentEntity) args[0];
                        if (e.getUuid() != null) {
                            store.put(e.getUuid(), e);
                        }
                        yield e;
                    }
                    case "findByUuid" -> Optional.ofNullable(store.get(args[0]));
                    case "findByProviderReference" -> Optional.empty();
                    default -> Optional.empty();
                }
        );
    }
}
