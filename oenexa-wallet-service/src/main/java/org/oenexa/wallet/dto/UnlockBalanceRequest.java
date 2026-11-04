package org.oenexa.wallet.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UnlockBalanceRequest {

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.000000000000000001", message = "Amount must be greater than zero")
    private BigDecimal amount;

    private String reason;
}
