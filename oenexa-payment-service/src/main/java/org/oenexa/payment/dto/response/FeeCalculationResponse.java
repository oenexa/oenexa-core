package org.oenexa.payment.dto.response;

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
public class FeeCalculationResponse {

    private PaymentEntity.PaymentType paymentType;
    private BigDecimal amount;
    private BigDecimal fee;
    private BigDecimal effectiveRate;
    private BigDecimal totalCharged;
}
