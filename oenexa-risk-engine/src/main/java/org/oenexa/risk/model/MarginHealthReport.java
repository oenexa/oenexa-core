package org.oenexa.risk.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MarginHealthReport {

    private Long userId;
    private BigDecimal portfolioEquity;
    private BigDecimal borrowedAmount;
    private BigDecimal maintenanceMarginRequirement;
    private BigDecimal marginRatio;
    private BigDecimal healthFactor;
    private MarginStatus status;
    private boolean liquidationRequired;
    private LocalDateTime evaluatedAt;

    public enum MarginStatus {
        HEALTHY,
        MODERATE,
        WARNING_CALL,
        LIQUIDATION_REQUIRED
    }
}
