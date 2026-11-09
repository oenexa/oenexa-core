package org.oenexa.asset.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "asset_market_stats", indexes = {
    @Index(name = "idx_market_stats_symbol", columnList = "symbol", unique = true),
    @Index(name = "idx_market_stats_rank", columnList = "market_cap_rank")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AssetMarketStatsEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "asset_id")
    private Long assetId;

    @Column(nullable = false, unique = true, length = 20)
    private String symbol;

    @Column(precision = 24, scale = 8)
    private BigDecimal price;

    @Column(name = "volume_24h", precision = 36, scale = 4)
    private BigDecimal volume24h;

    @Column(name = "market_cap", precision = 36, scale = 4)
    private BigDecimal marketCap;

    @Column(precision = 36, scale = 4)
    private BigDecimal fdv;

    @Column(name = "market_cap_rank")
    private Integer marketCapRank;

    @Column(name = "liquidity_score", precision = 8, scale = 4)
    private BigDecimal liquidityScore;

    @Column(name = "change_24h", precision = 12, scale = 4)
    private BigDecimal change24h;

    @Column(name = "change_7d", precision = 12, scale = 4)
    private BigDecimal change7d;

    @Column(name = "change_30d", precision = 12, scale = 4)
    private BigDecimal change30d;

    @Column(name = "high_24h", precision = 24, scale = 8)
    private BigDecimal high24h;

    @Column(name = "low_24h", precision = 24, scale = 8)
    private BigDecimal low24h;

    @UpdateTimestamp
    @Column(name = "last_updated_at")
    private Instant lastUpdatedAt;
}
