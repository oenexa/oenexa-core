package org.oenexa.payment.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.oenexa.payment.entity.PaymentEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentResponse {

    private Long id;
    private String uuid;
    private Long userId;
    private PaymentEntity.PaymentType paymentType;
    private PaymentEntity.PaymentDirection paymentDirection;
    private BigDecimal amount;
    private String currency;
    private BigDecimal fee;
    private BigDecimal netAmount;
    private PaymentEntity.PaymentStatus status;
    private String provider;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
