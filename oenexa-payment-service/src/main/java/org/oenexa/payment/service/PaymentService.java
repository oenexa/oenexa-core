package org.oenexa.payment.service;

import org.oenexa.payment.dto.request.FeeCalculationRequest;
import org.oenexa.payment.dto.request.InitiatePaymentRequest;
import org.oenexa.payment.dto.response.FeeCalculationResponse;
import org.oenexa.payment.dto.response.PaymentResponse;
import org.oenexa.payment.entity.PaymentEntity;

import java.math.BigDecimal;
import java.util.List;

public interface PaymentService {

    PaymentResponse initiatePayment(InitiatePaymentRequest request);

    PaymentResponse initiatePayment(InitiatePaymentRequest request, String idempotencyKey);

    FeeCalculationResponse calculateFeeDetails(FeeCalculationRequest request);

    PaymentResponse getPayment(String uuid);

    List<PaymentResponse> getUserPayments(Long userId);

    PaymentResponse capturePayment(String uuid, String providerReference);

    PaymentResponse refundPayment(String uuid, String reason);

    BigDecimal calculateFee(PaymentEntity.PaymentType type, BigDecimal amount);

    PaymentEntity initiatePayment(
            Long userId,
            PaymentEntity.PaymentType type,
            PaymentEntity.PaymentDirection direction,
            BigDecimal amount,
            String currency
    );
}
