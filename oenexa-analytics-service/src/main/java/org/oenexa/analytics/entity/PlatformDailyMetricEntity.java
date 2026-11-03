package org.oenexa.analytics.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.*;
import org.oenexa.common.entity.AuditableEntity;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "platform_daily_metrics")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformDailyMetricEntity extends AuditableEntity {

    @Column(name = "metric_date", nullable = false, unique = true)
    private LocalDate metricDate;

    @Column(name = "active_users_count", nullable = false)
    @Builder.Default
    private Long activeUsersCount = 0L;

    @Column(name = "new_registrations_count", nullable = false)
    @Builder.Default
    private Long newRegistrationsCount = 0L;

    @Column(name = "total_trades_count", nullable = false)
    @Builder.Default
    private Long totalTradesCount = 0L;

    @Column(name = "total_volume_usdt", nullable = false, precision = 24, scale = 8)
    @Builder.Default
    private BigDecimal totalVolumeUsdt = BigDecimal.ZERO;

    @Column(name = "total_fee_revenue_usdt", nullable = false, precision = 24, scale = 8)
    @Builder.Default
    private BigDecimal totalFeeRevenueUsdt = BigDecimal.ZERO;

    @Column(name = "average_trade_size_usdt", nullable = false, precision = 24, scale = 8)
    @Builder.Default
    private BigDecimal averageTradeSizeUsdt = BigDecimal.ZERO;

    @Column(name = "system_uptime_pct", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal systemUptimePct = new BigDecimal("99.99");
}
