package org.oenexa.analytics.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.*;
import org.oenexa.common.entity.AuditableEntity;

import java.math.BigDecimal;

@Entity
@Table(name = "trading_volume_metrics")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TradingVolumeMetricEntity extends AuditableEntity {

    @Column(name = "symbol", nullable = false, unique = true, length = 20)
    private String symbol;

    @Column(name = "volume_24h", nullable = false, precision = 24, scale = 8)
    @Builder.Default
    private BigDecimal volume24h = BigDecimal.ZERO;

    @Column(name = "high_price_24h", nullable = false, precision = 24, scale = 8)
    @Builder.Default
    private BigDecimal highPrice24h = BigDecimal.ZERO;

    @Column(name = "low_price_24h", nullable = false, precision = 24, scale = 8)
    @Builder.Default
    private BigDecimal lowPrice24h = BigDecimal.ZERO;

    @Column(name = "last_price", nullable = false, precision = 24, scale = 8)
    @Builder.Default
    private BigDecimal lastPrice = BigDecimal.ZERO;

    @Column(name = "price_change_percent_24h", nullable = false, precision = 8, scale = 4)
    @Builder.Default
    private BigDecimal priceChangePercent24h = BigDecimal.ZERO;

    @Column(name = "trades_count_24h", nullable = false)
    @Builder.Default
    private Long tradesCount24h = 0L;

    @Column(name = "quote_volume_24h", nullable = false, precision = 24, scale = 8)
    @Builder.Default
    private BigDecimal quoteVolume24h = BigDecimal.ZERO;
}
