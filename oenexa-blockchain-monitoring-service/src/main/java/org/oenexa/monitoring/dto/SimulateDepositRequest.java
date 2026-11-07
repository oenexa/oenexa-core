package org.oenexa.monitoring.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SimulateDepositRequest {
    @NotBlank(message = "blockchain is required")
    private String blockchain;

    @NotBlank(message = "currency is required")
    private String currency;

    @NotNull(message = "amount is required")
    @DecimalMin(value = "0.000000000000000001", message = "amount must be positive")
    private BigDecimal amount;

    private String senderAddress;

    @NotBlank(message = "destinationAddress is required")
    private String destinationAddress;

    private String memoTag;

    private String txHash;

    private Long blockNumber;

    private Integer confirmationCount;
}
