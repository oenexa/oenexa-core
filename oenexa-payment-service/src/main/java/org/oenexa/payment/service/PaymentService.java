package org.oenexa.payment.service;

import org.oenexa.payment.dto.request.FeeCalculationRequest;
import org.oenexa.payment.dto.request.InitiatePaymentRequest;
import org.oenexa.payment.dto.response.FeeCalculationResponse;
import org.oenexa.payment.dto.response.PaymentResponse;
import org.oenexa.payment.entity.PaymentEntity;

import java.math.BigDecimal;

public interface PaymentService {

    /**
     * Initiates a payment transaction using validated enterprise DTO.
     */
    PaymentResponse initiatePayment(InitiatePaymentRequest request);

    /**
     * Calculates fee details and returns structured calculation response.
     */
    FeeCalculationResponse calculateFeeDetails(FeeCalculationRequest request);

    /**
     * Legacy fee calculation by type and amount.
     */
    BigDecimal calculateFee(PaymentEntity.PaymentType type, BigDecimal amount);

    /**
     * Legacy payment initiation by raw parameters.
     */
    PaymentEntity initiatePayment(
            Long userId,
            PaymentEntity.PaymentType type,
            PaymentEntity.PaymentDirection direction,
            BigDecimal amount,
            String currency
    );
}
