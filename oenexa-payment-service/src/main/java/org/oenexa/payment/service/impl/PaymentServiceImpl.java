package org.oenexa.payment.service.impl;

import org.oenexa.payment.dto.request.FeeCalculationRequest;
import org.oenexa.payment.dto.request.InitiatePaymentRequest;
import org.oenexa.payment.dto.response.FeeCalculationResponse;
import org.oenexa.payment.dto.response.PaymentResponse;
import org.oenexa.payment.entity.PaymentEntity;
import org.oenexa.payment.service.PaymentService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class PaymentServiceImpl implements PaymentService {

    private static final BigDecimal CARD_FEE_RATE = new BigDecimal("0.015"); // 1.5%

    @Override
    public BigDecimal calculateFee(PaymentEntity.PaymentType type, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        if (type == PaymentEntity.PaymentType.CARD) {
            return amount.multiply(CARD_FEE_RATE).setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public FeeCalculationResponse calculateFeeDetails(FeeCalculationRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Fee calculation request cannot be null");
        }
        BigDecimal fee = calculateFee(request.getType(), request.getAmount());
        BigDecimal rate = request.getType() == PaymentEntity.PaymentType.CARD ? CARD_FEE_RATE : BigDecimal.ZERO;
        BigDecimal totalCharged = request.getAmount().add(fee);

        return FeeCalculationResponse.builder()
                .paymentType(request.getType())
                .amount(request.getAmount())
                .fee(fee)
                .effectiveRate(rate)
                .totalCharged(totalCharged)
                .build();
    }

    @Override
    public PaymentResponse initiatePayment(InitiatePaymentRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Payment request cannot be null");
        }

        PaymentEntity entity = initiatePayment(
                request.getUserId(),
                request.getType(),
                request.getDirection(),
                request.getAmount(),
                request.getCurrency()
        );

        if (request.getProvider() != null) {
            entity.setProvider(request.getProvider());
        }
        if (request.getMetadata() != null) {
            entity.setMetadata(request.getMetadata());
        }

        BigDecimal netAmount = request.getDirection() == PaymentEntity.PaymentDirection.INBOUND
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

    @Override
    public PaymentEntity initiatePayment(
            Long userId,
            PaymentEntity.PaymentType type,
            PaymentEntity.PaymentDirection direction,
            BigDecimal amount,
            String currency
    ) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        if (currency == null || currency.trim().isEmpty()) {
            throw new IllegalArgumentException("Currency is required");
        }

        BigDecimal fee = calculateFee(type, amount);
        LocalDateTime now = LocalDateTime.now();

        PaymentEntity entity = PaymentEntity.builder()
                .userId(userId)
                .paymentType(type)
                .paymentDirection(direction)
                .amount(amount)
                .currency(currency.toUpperCase())
                .fee(fee)
                .status(PaymentEntity.PaymentStatus.INITIATED)
                .build();

        entity.setUuid(UUID.randomUUID().toString());
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        entity.setVersion(0L);

        return entity;
    }
}
