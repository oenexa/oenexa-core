package org.oenexa.asset.dto;

import jakarta.validation.constraints.*;
import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateAssetRequest {

    @NotBlank(message = "Asset symbol is required")
    @Size(min = 2, max = 20, message = "Symbol must be between 2 and 20 characters")
    private String symbol;

    @NotBlank(message = "Asset name is required")
    @Size(max = 100, message = "Name must not exceed 100 characters")
    private String name;

    @NotNull(message = "Decimals is required")
    @Min(value = 0, message = "Decimals cannot be negative")
    @Max(value = 36, message = "Decimals cannot exceed 36")
    private Integer decimals;

    private String iconUrl;

    private String websiteUrl;

    private String launchDate;

    private String description;

    private String coingeckoId;

    @DecimalMin(value = "0.0", inclusive = true)
    private BigDecimal minDeposit;

    @DecimalMin(value = "0.0", inclusive = true)
    private BigDecimal minWithdrawal;

    @DecimalMin(value = "0.0", inclusive = true)
    private BigDecimal maxWithdrawal24h;

    private Boolean isBaseQuote;
}
