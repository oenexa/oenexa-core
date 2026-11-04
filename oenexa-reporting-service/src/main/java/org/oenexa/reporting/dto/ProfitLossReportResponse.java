package org.oenexa.reporting.dto;

import lombok.*;
import org.oenexa.reporting.entity.ReportPeriod;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfitLossReportResponse {
    private Long id;
    private String uuid;
    private String userId;
    private ReportPeriod period;
    private LocalDate startDate;
    private LocalDate endDate;
    private BigDecimal realizedPnl;
    private BigDecimal unrealizedPnl;
    private BigDecimal totalFeesPaid;
    private BigDecimal winRate;
    private Integer totalTrades;
    private Integer winningTrades;
    private Integer losingTrades;
    private BigDecimal netProfit;
    private String currency;
}
