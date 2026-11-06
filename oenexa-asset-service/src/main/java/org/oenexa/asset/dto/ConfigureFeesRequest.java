package org.oenexa.asset.dto;

import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfigureFeesRequest {

    private Long networkId;

    @NotBlank(message = "Tier is required")
    private String tier; // STANDARD, VIP1, INSTITUTIONAL

    @DecimalMin(value = "0.0", inclusive = true)
    private BigDecimal makerFeePercent;

    @DecimalMin(value = "0.0", inclusive = true)
    private BigDecimal takerFeePercent;

    @DecimalMin(value = "0.0", inclusive = true)
    private BigDecimal fixedWithdrawalFee;

    @DecimalMin(value = "0.0", inclusive = true)
    private BigDecimal percentageWithdrawalFee;
}
