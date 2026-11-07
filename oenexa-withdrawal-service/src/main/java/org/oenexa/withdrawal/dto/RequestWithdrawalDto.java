package org.oenexa.withdrawal.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record RequestWithdrawalDto(
    @NotBlank String userId,
    @NotBlank String asset,
    @NotBlank String network,
    @NotBlank String destinationAddress,
    @NotNull @DecimalMin("0.00000001") BigDecimal amount,
    @NotBlank String twoFactorCode
) {}
