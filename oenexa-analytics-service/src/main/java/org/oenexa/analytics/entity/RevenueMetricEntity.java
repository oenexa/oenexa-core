package org.oenexa.analytics.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.*;
import org.oenexa.common.entity.AuditableEntity;

import java.math.BigDecimal;

@Entity
@Table(name = "revenue_metrics")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RevenueMetricEntity extends AuditableEntity {

    @Column(name = "period", nullable = false, unique = true, length = 20)
    private String period;

    @Column(name = "trading_fee_revenue", nullable = false, precision = 24, scale = 8)
    @Builder.Default
    private BigDecimal tradingFeeRevenue = BigDecimal.ZERO;

    @Column(name = "withdrawal_fee_revenue", nullable = false, precision = 24, scale = 8)
    @Builder.Default
    private BigDecimal withdrawalFeeRevenue = BigDecimal.ZERO;

    @Column(name = "listing_fee_revenue", nullable = false, precision = 24, scale = 8)
    @Builder.Default
    private BigDecimal listingFeeRevenue = BigDecimal.ZERO;

    @Column(name = "subscription_revenue", nullable = false, precision = 24, scale = 8)
    @Builder.Default
    private BigDecimal subscriptionRevenue = BigDecimal.ZERO;

    @Column(name = "total_gross_revenue", nullable = false, precision = 24, scale = 8)
    @Builder.Default
    private BigDecimal totalGrossRevenue = BigDecimal.ZERO;

    @Column(name = "net_profit", nullable = false, precision = 24, scale = 8)
    @Builder.Default
    private BigDecimal netProfit = BigDecimal.ZERO;

    @Column(name = "currency", nullable = false, length = 10)
    @Builder.Default
    private String currency = "USDT";
}
