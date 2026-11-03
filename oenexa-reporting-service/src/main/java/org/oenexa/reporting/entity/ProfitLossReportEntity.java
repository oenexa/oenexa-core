package org.oenexa.reporting.entity;

import jakarta.persistence.*;
import lombok.*;
import org.oenexa.common.entity.AuditableEntity;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "profit_loss_reports")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfitLossReportEntity extends AuditableEntity {

    @Column(name = "user_id", nullable = false, length = 64)
    private String userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "period", nullable = false, length = 32)
    private ReportPeriod period;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "realized_pnl", nullable = false, precision = 19, scale = 4)
    private BigDecimal realizedPnl;

    @Column(name = "unrealized_pnl", nullable = false, precision = 19, scale = 4)
    private BigDecimal unrealizedPnl;

    @Column(name = "total_fees_paid", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalFeesPaid;

    @Column(name = "win_rate", precision = 5, scale = 2)
    private BigDecimal winRate;

    @Column(name = "total_trades", nullable = false)
    private Integer totalTrades;

    @Column(name = "winning_trades", nullable = false)
    private Integer winningTrades;

    @Column(name = "losing_trades", nullable = false)
    private Integer losingTrades;

    @Column(name = "net_profit", nullable = false, precision = 19, scale = 4)
    private BigDecimal netProfit;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency;
}
