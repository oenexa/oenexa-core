package org.oenexa.asset.dto;

import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConfigureNetworkRequest {

    @NotBlank(message = "Blockchain is required")
    private String blockchain;

    @NotBlank(message = "Network name is required")
    private String networkName;

    private String contractAddress;

    @NotNull(message = "Decimals is required")
    @Min(0)
    @Max(36)
    private Integer decimals;

    @DecimalMin(value = "0.0", inclusive = true)
    private BigDecimal minDeposit;

    @DecimalMin(value = "0.0", inclusive = true)
    private BigDecimal minWithdrawal;

    @DecimalMin(value = "0.0", inclusive = true)
    private BigDecimal withdrawalFee;

    @Min(1)
    private Integer confirmationCount;

    private Boolean memoRequired;

    private Long gasLimit;
}
