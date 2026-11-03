package org.oenexa.analytics.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RevenueMetricsResponse {
    private Long id;
    private String uuid;
    private String period;
    private BigDecimal tradingFeeRevenue;
    private BigDecimal withdrawalFeeRevenue;
    private BigDecimal listingFeeRevenue;
    private BigDecimal subscriptionRevenue;
    private BigDecimal totalGrossRevenue;
    private BigDecimal netProfit;
    private String currency;
    private LocalDateTime updatedAt;
}
