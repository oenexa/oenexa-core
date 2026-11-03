package org.oenexa.risk.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MarginEvaluationRequest {

    @NotNull(message = "User ID is required")
    private Long userId;

    @NotNull(message = "Portfolio equity is required")
    @Positive(message = "Portfolio equity must be strictly positive")
    private BigDecimal portfolioEquity;

    @NotNull(message = "Borrowed amount is required")
    private BigDecimal borrowedAmount;

    @NotNull(message = "Maintenance margin requirement is required")
    @Positive(message = "Maintenance margin requirement must be positive")
    private BigDecimal maintenanceMarginRequirement;
}
