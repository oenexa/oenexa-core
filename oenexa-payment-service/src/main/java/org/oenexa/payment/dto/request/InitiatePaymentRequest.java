package org.oenexa.payment.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.oenexa.payment.entity.PaymentEntity;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InitiatePaymentRequest {

    @NotNull(message = "User ID is required")
    private Long userId;

    @NotNull(message = "Payment type is required")
    private PaymentEntity.PaymentType type;

    @NotNull(message = "Payment direction is required")
    private PaymentEntity.PaymentDirection direction;

    @NotNull(message = "Payment amount is required")
    @Positive(message = "Payment amount must be strictly positive")
    private BigDecimal amount;

    @NotBlank(message = "Currency code is required")
    private String currency;

    private String provider;
    private String metadata;
}
