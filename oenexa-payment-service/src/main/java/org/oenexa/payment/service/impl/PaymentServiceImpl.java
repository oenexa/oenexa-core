package org.oenexa.payment.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.OenexaEventEnvelope;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.payment.dto.request.FeeCalculationRequest;
import org.oenexa.payment.dto.request.InitiatePaymentRequest;
import org.oenexa.payment.dto.response.FeeCalculationResponse;
import org.oenexa.payment.dto.response.PaymentResponse;
import org.oenexa.payment.entity.PaymentEntity;
import org.oenexa.payment.repository.PaymentRepository;
import org.oenexa.payment.service.PaymentService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Transactional payment orchestration service supporting deterministic fee schedules,
 * idempotency keys, full payment state transitions (INITIATED -> COMPLETED -> REFUNDED),
 * and durable JPA persistence with Kafka lifecycle event publication.
 */
@Slf4j
@Service
public class PaymentServiceImpl implements PaymentService {

    @Value("${oenexa.payment.card-fee-rate:0.015}")
    private BigDecimal cardFeeRate = new BigDecimal("0.015");

    private final Map<PaymentEntity.PaymentType, BigDecimal> dynamicFeeRates = new ConcurrentHashMap<>();

    public void updateFeeRate(PaymentEntity.PaymentType type, BigDecimal rate) {
        if (type == null || rate == null || rate.compareTo(BigDecimal.ZERO) < 0 || rate.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException("Valid payment type and fee rate between 0 and 1 are required");
        }
        dynamicFeeRates.put(type, rate);
    }

    public BigDecimal resolveFeeRate(PaymentEntity.PaymentType type) {
        if (type == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal configured = dynamicFeeRates.get(type);
        if (configured != null) {
            return configured;
        }
        return type == PaymentEntity.PaymentType.CARD ? cardFeeRate : BigDecimal.ZERO;
    }

    private final PaymentRepository paymentRepository;
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public PaymentServiceImpl(PaymentRepository paymentRepository) {
        this(paymentRepository, null);
    }

    @Autowired
    public PaymentServiceImpl(
            PaymentRepository paymentRepository,
            @Autowired(required = false) KafkaTemplate<String, Object> kafkaTemplate
    ) {
        this.paymentRepository = Objects.requireNonNull(paymentRepository, "paymentRepository is required");
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    @Transactional
    public PaymentResponse initiatePayment(InitiatePaymentRequest request) {
        return initiatePayment(request, null);
    }

    @Override
    @Transactional
    public PaymentResponse initiatePayment(InitiatePaymentRequest request, String idempotencyKey) {
        if (request == null) {
            throw new IllegalArgumentException("InitiatePaymentRequest must not be null");
        }
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var existing = paymentRepository.findByProviderReference(idempotencyKey.trim());
            if (existing.isPresent()) {
                return toResponse(existing.get());
            }
        }
        PaymentEntity entity = buildPaymentEntity(
                request.getUserId(), request.getType(), request.getDirection(),
                request.getAmount(), request.getCurrency(), request.getProvider(),
                idempotencyKey != null && !idempotencyKey.isBlank() ? idempotencyKey.trim() : null,
                request.getMetadata()
        );
        PaymentEntity saved = paymentRepository.save(entity);
        publishLifecycleEvent(EventTopics.PAYMENT_AUTHORIZED, saved);
        return toResponse(saved);
    }

    @Override
    public FeeCalculationResponse calculateFeeDetails(FeeCalculationRequest request) {
        if (request == null || request.getType() == null) {
            throw new IllegalArgumentException("FeeCalculationRequest and payment type must not be null");
        }
        BigDecimal amount = request.getAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal fee = calculateFee(request.getType(), amount);
        BigDecimal effectiveRate = resolveFeeRate(request.getType());
        return FeeCalculationResponse.builder()
                .paymentType(request.getType())
                .amount(amount)
                .fee(fee)
                .effectiveRate(effectiveRate)
                .totalCharged(amount.add(fee).setScale(2, RoundingMode.HALF_UP))
                .build();
    }

    @Override
    public PaymentResponse getPayment(String uuid) {
        if (uuid == null || uuid.isBlank()) {
            throw new IllegalArgumentException("Payment UUID must not be blank");
        }
        PaymentEntity entity = paymentRepository.findByUuid(uuid.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Payment", "uuid", uuid));
        return toResponse(entity);
    }

    @Override
    public List<PaymentResponse> getUserPayments(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("userId must not be null");
        }
        return paymentRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(PaymentServiceImpl::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public PaymentResponse capturePayment(String uuid, String providerReference) {
        PaymentEntity entity = paymentRepository.findByUuid(uuid)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", "uuid", uuid));
        if (entity.getStatus() == PaymentEntity.PaymentStatus.COMPLETED) {
            return toResponse(entity);
        }
        if (entity.getStatus() != PaymentEntity.PaymentStatus.INITIATED
                && entity.getStatus() != PaymentEntity.PaymentStatus.PROCESSING) {
            throw new BusinessException("Cannot capture payment in status " + entity.getStatus(), HttpStatus.CONFLICT);
        }
        entity.setStatus(PaymentEntity.PaymentStatus.COMPLETED);
        if (providerReference != null && !providerReference.isBlank()) {
            entity.setProviderReference(providerReference.trim());
        }
        entity.setCompletedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());
        PaymentEntity saved = paymentRepository.save(entity);
        publishLifecycleEvent(EventTopics.PAYMENT_CAPTURED, saved);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public PaymentResponse refundPayment(String uuid, String reason) {
        PaymentEntity entity = paymentRepository.findByUuid(uuid)
                .orElseThrow(() -> new ResourceNotFoundException("Payment", "uuid", uuid));
        if (entity.getStatus() != PaymentEntity.PaymentStatus.COMPLETED) {
            throw new BusinessException("Only COMPLETED payments can be refunded", HttpStatus.CONFLICT);
        }
        entity.setStatus(PaymentEntity.PaymentStatus.REFUNDED);
        entity.setMetadata(reason != null ? reason : "REFUNDED");
        entity.setUpdatedAt(LocalDateTime.now());
        PaymentEntity saved = paymentRepository.save(entity);
        publishLifecycleEvent("payment.refunded", saved);
        return toResponse(saved);
    }

    @Override
    public BigDecimal calculateFee(PaymentEntity.PaymentType type, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be strictly positive");
        }
        BigDecimal rate = resolveFeeRate(type);
        return amount.multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    @Transactional
    public PaymentEntity initiatePayment(
            Long userId,
            PaymentEntity.PaymentType type,
            PaymentEntity.PaymentDirection direction,
            BigDecimal amount,
            String currency
    ) {
        PaymentEntity entity = buildPaymentEntity(userId, type, direction, amount, currency, null, null, null);
        return paymentRepository.save(entity);
    }

    private PaymentEntity buildPaymentEntity(
            Long userId,
            PaymentEntity.PaymentType type,
            PaymentEntity.PaymentDirection direction,
            BigDecimal amount,
            String currency,
            String provider,
            String providerReference,
            String metadata
    ) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Payment amount must be strictly positive");
        }
        if (currency == null || currency.isBlank()) {
            throw new IllegalArgumentException("Currency code must not be blank");
        }
        if (type == null || direction == null || userId == null) {
            throw new IllegalArgumentException("userId, paymentType, and direction are required");
        }
        BigDecimal normalizedAmount = amount.setScale(2, RoundingMode.HALF_UP);
        BigDecimal fee = calculateFee(type, normalizedAmount);
        LocalDateTime now = LocalDateTime.now();

        PaymentEntity entity = PaymentEntity.builder()
                .userId(userId)
                .paymentType(type)
                .paymentDirection(direction)
                .amount(normalizedAmount)
                .currency(currency.trim().toUpperCase())
                .fee(fee)
                .status(PaymentEntity.PaymentStatus.INITIATED)
                .provider(provider)
                .providerReference(providerReference)
                .metadata(metadata)
                .build();
        entity.setUuid(UUID.randomUUID().toString());
        entity.setVersion(0L);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        return entity;
    }

    private static PaymentResponse toResponse(PaymentEntity entity) {
        BigDecimal netAmount = entity.getPaymentDirection() == PaymentEntity.PaymentDirection.INBOUND
                ? entity.getAmount().subtract(entity.getFee())
                : entity.getAmount().add(entity.getFee());
        return PaymentResponse.builder()
                .id(entity.getId())
                .uuid(entity.getUuid())
                .userId(entity.getUserId())
                .paymentType(entity.getPaymentType())
                .paymentDirection(entity.getPaymentDirection())
                .amount(entity.getAmount())
                .currency(entity.getCurrency())
                .fee(entity.getFee())
                .netAmount(netAmount)
                .status(entity.getStatus())
                .provider(entity.getProvider())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private void publishLifecycleEvent(String eventType, PaymentEntity entity) {
        if (kafkaTemplate != null) {
            try {
                var envelope = OenexaEventEnvelope.of(
                        "oenexa-payment-service",
                        eventType,
                        String.valueOf(entity.getUserId()),
                        null,
                        entity.getUuid(),
                        Map.of(
                                "paymentUuid", entity.getUuid(),
                                "status", entity.getStatus().name(),
                                "amount", entity.getAmount().toPlainString(),
                                "currency", entity.getCurrency()
                        )
                );
                kafkaTemplate.send(EventTopics.TOPIC_PAYMENT_EVENTS, entity.getUuid(), envelope);
            } catch (Exception ex) {
                log.warn("Failed to publish payment lifecycle event {}: {}", eventType, ex.getMessage());
            }
        }
    }
}
